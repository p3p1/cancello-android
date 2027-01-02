#include "ota.h"
#include <string.h>
#include "driver/gpio.h"
#include "esp_app_desc.h"
#include "esp_event.h"
#include "esp_http_server.h"
#include "esp_log.h"
#include "esp_netif.h"
#include "esp_ota_ops.h"
#include "esp_system.h"
#include "esp_timer.h"
#include "esp_wifi.h"
#include "freertos/FreeRTOS.h"
#include "freertos/task.h"
#include "nvs.h"
#include "relay.h"

static const char *TAG = "ota";

#define BOOT_GPIO 9
#define HOLD_MS 3000
#define OTA_SSID "Casa-OTA"
#define OTA_WINDOW_US (5LL * 60 * 1000000)
#define VALID_AFTER_MS 30000
#define PASS_MAX 63

static volatile bool s_active = false;
static volatile bool s_uploading = false;

static const char PAGE[] =
    "<!doctype html><html lang=it><meta charset=utf-8>"
    "<meta name=viewport content='width=device-width,initial-scale=1'>"
    "<title>Casa OTA</title><body style='font-family:sans-serif;padding:24px'>"
    "<h1>Aggiorna Casa</h1><p>Scegli il file <b>casa_esp32c3.bin</b></p>"
    "<input type=file id=f accept=.bin><p><button id=b>Carica</button></p><p id=s></p>"
    "<script>b.onclick=async()=>{if(!f.files[0])return;b.disabled=true;"
    "s.textContent='Caricamento in corso...';"
    "try{const r=await fetch('/update',{method:'POST',body:f.files[0]});"
    "s.textContent=await r.text()}catch(e){s.textContent='Errore di rete'}"
    "b.disabled=false}</script></body></html>";

static bool load_password(char out[PASS_MAX + 1])
{
    nvs_handle_t h;
    if (nvs_open("ota", NVS_READONLY, &h) != ESP_OK) {
        return false;
    }
    size_t len = PASS_MAX + 1;
    esp_err_t err = nvs_get_str(h, "pass", out, &len);
    nvs_close(h);
    return err == ESP_OK;
}

bool ota_has_password(void)
{
    char pass[PASS_MAX + 1];
    return load_password(pass);
}

esp_err_t ota_set_password(const char *password)
{
    size_t n = strlen(password);
    if (n < 8 || n > PASS_MAX) {
        return ESP_ERR_INVALID_ARG;
    }
    nvs_handle_t h;
    esp_err_t err = nvs_open("ota", NVS_READWRITE, &h);
    if (err != ESP_OK) {
        return err;
    }
    err = nvs_set_str(h, "pass", password);
    if (err == ESP_OK) {
        err = nvs_commit(h);
    }
    nvs_close(h);
    return err;
}

static esp_err_t page_get(httpd_req_t *req)
{
    httpd_resp_set_type(req, "text/html");
    return httpd_resp_send(req, PAGE, HTTPD_RESP_USE_STRLEN);
}

static esp_err_t fail(httpd_req_t *req, const char *msg)
{
    s_uploading = false;
    ESP_LOGE(TAG, "%s", msg);
    httpd_resp_set_status(req, "400 Bad Request");
    httpd_resp_sendstr(req, msg);
    return ESP_FAIL;
}

static esp_err_t update_post(httpd_req_t *req)
{
    static char buf[1024];
    const esp_partition_t *part = esp_ota_get_next_update_partition(NULL);
    if (part == NULL || req->content_len == 0 || req->content_len > part->size) {
        return fail(req, "File vuoto o troppo grande: usa casa_esp32c3.bin");
    }
    s_uploading = true;

    esp_ota_handle_t handle;
    if (esp_ota_begin(part, OTA_SIZE_UNKNOWN, &handle) != ESP_OK) {
        return fail(req, "Impossibile iniziare l'aggiornamento");
    }

    size_t left = req->content_len;
    int timeouts = 0;
    while (left > 0) {
        int n = httpd_req_recv(req, buf, left < sizeof buf ? left : sizeof buf);
        if (n == HTTPD_SOCK_ERR_TIMEOUT && ++timeouts < 5) {
            continue;
        }
        if (n <= 0 || esp_ota_write(handle, buf, n) != ESP_OK) {
            esp_ota_abort(handle);
            return fail(req, "Caricamento interrotto o file non valido");
        }
        timeouts = 0;
        left -= n;
    }

    if (esp_ota_end(handle) != ESP_OK) {
        return fail(req, "Immagine non valida");
    }
    esp_app_desc_t desc;
    if (esp_ota_get_partition_description(part, &desc) != ESP_OK ||
        strcmp(desc.project_name, esp_app_get_description()->project_name) != 0) {
        return fail(req, "Non e' il firmware di Casa: usa casa_esp32c3.bin");
    }
    if (esp_ota_set_boot_partition(part) != ESP_OK) {
        return fail(req, "Impossibile attivare il nuovo firmware");
    }

    httpd_resp_sendstr(req, "Aggiornato. L'ESP32 si riavvia.");
    vTaskDelay(pdMS_TO_TICKS(1500));
    esp_restart();
    return ESP_OK;
}

/* LED lampeggiante finché la rete è attiva, poi riavvio per tornare alla normalità. */
static void window_task(void *arg)
{
    (void)arg;
    int64_t start = esp_timer_get_time();
    int level = 0;
    while (esp_timer_get_time() - start < OTA_WINDOW_US || s_uploading) {
        gpio_set_level(LED_GPIO, level);
        level = !level;
        vTaskDelay(pdMS_TO_TICKS(250));
    }
    esp_restart();
}

esp_err_t ota_start(void)
{
    if (s_active) {
        return ESP_OK;
    }
    char pass[PASS_MAX + 1];
    if (!load_password(pass)) {
        ESP_LOGW(TAG, "Imposta prima la password: otapass <almeno 8 caratteri>");
        return ESP_ERR_INVALID_STATE;
    }
    s_active = true;

    ESP_ERROR_CHECK(esp_netif_init());
    ESP_ERROR_CHECK(esp_event_loop_create_default());
    esp_netif_create_default_wifi_ap();
    wifi_init_config_t init = WIFI_INIT_CONFIG_DEFAULT();
    ESP_ERROR_CHECK(esp_wifi_init(&init));

    wifi_config_t cfg = {
        .ap = {
            .ssid = OTA_SSID,
            .ssid_len = strlen(OTA_SSID),
            .channel = 6,
            .authmode = WIFI_AUTH_WPA2_PSK,
            .max_connection = 1,
        },
    };
    strncpy((char *)cfg.ap.password, pass, sizeof cfg.ap.password - 1);
    ESP_ERROR_CHECK(esp_wifi_set_mode(WIFI_MODE_AP));
    ESP_ERROR_CHECK(esp_wifi_set_config(WIFI_IF_AP, &cfg));
    ESP_ERROR_CHECK(esp_wifi_start());

    httpd_handle_t server = NULL;
    httpd_config_t http = HTTPD_DEFAULT_CONFIG();
    http.stack_size = 8192;
    ESP_ERROR_CHECK(httpd_start(&server, &http));
    const httpd_uri_t get = {.uri = "/", .method = HTTP_GET, .handler = page_get};
    const httpd_uri_t post = {.uri = "/update", .method = HTTP_POST, .handler = update_post};
    httpd_register_uri_handler(server, &get);
    httpd_register_uri_handler(server, &post);

    xTaskCreate(window_task, "ota_window", 3072, NULL, 4, NULL);
    ESP_LOGI(TAG, "Rete %s attiva per 5 minuti: http://192.168.4.1", OTA_SSID);
    return ESP_OK;
}

static void button_task(void *arg)
{
    (void)arg;
    int held_ms = 0;
    while (1) {
        held_ms = gpio_get_level(BOOT_GPIO) == 0 ? held_ms + 100 : 0;
        if (held_ms == HOLD_MS) {
            ota_start();
        }
        vTaskDelay(pdMS_TO_TICKS(100));
    }
}

/*
 * Dopo un aggiornamento il nuovo firmware è "in prova": se si riavvia prima di
 * questa conferma, il bootloader torna alla versione precedente.
 */
static void confirm_task(void *arg)
{
    (void)arg;
    vTaskDelay(pdMS_TO_TICKS(VALID_AFTER_MS));
    esp_ota_mark_app_valid_cancel_rollback();
    vTaskDelete(NULL);
}

void ota_init(void)
{
    gpio_config_t io = {
        .pin_bit_mask = 1ULL << BOOT_GPIO,
        .mode = GPIO_MODE_INPUT,
        .pull_up_en = GPIO_PULLUP_ENABLE,
    };
    gpio_config(&io);
    xTaskCreate(button_task, "ota_button", 4096, NULL, 3, NULL);
    xTaskCreate(confirm_task, "ota_confirm", 3072, NULL, 2, NULL);
}
