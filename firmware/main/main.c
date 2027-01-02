#include "esp_log.h"
#include "nvs_flash.h"
#include "ble_gate.h"
#include "console.h"
#include "keys.h"
#include "ota.h"
#include "relay.h"

static const char *TAG = "casa";

void app_main(void)
{
    esp_err_t err = nvs_flash_init();
    if (err == ESP_ERR_NVS_NO_FREE_PAGES || err == ESP_ERR_NVS_NEW_VERSION_FOUND) {
        ESP_ERROR_CHECK(nvs_flash_erase());
        err = nvs_flash_init();
    }
    ESP_ERROR_CHECK(err);

    relay_init();
    keys_init();
    ble_gate_start();
    console_start();
    ota_init();

    ESP_LOGI(TAG, "Avviato. Simulazione relè: %s", relay_is_dry_run() ? "ON" : "OFF");
}
