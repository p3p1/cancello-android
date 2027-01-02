#include "console.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "driver/usb_serial_jtag.h"
#include "driver/usb_serial_jtag_vfs.h"
#include "esp_app_desc.h"
#include "esp_err.h"
#include "esp_system.h"
#include "freertos/FreeRTOS.h"
#include "freertos/task.h"
#include "keys.h"
#include "ota.h"
#include "relay.h"
#include "verify.h"

static int hex_nibble(char c)
{
    if (c >= '0' && c <= '9') return c - '0';
    if (c >= 'a' && c <= 'f') return c - 'a' + 10;
    if (c >= 'A' && c <= 'F') return c - 'A' + 10;
    return -1;
}

static bool hex_decode(const char *hex, uint8_t *out, size_t out_max, size_t *out_len)
{
    size_t n = strlen(hex);
    if (n == 0 || n % 2 != 0 || n / 2 > out_max) return false;
    for (size_t i = 0; i < n / 2; i++) {
        int hi = hex_nibble(hex[2 * i]);
        int lo = hex_nibble(hex[2 * i + 1]);
        if (hi < 0 || lo < 0) return false;
        out[i] = (uint8_t)((hi << 4) | lo);
    }
    *out_len = n / 2;
    return true;
}

static void print_hex(const uint8_t *data, size_t len)
{
    for (size_t i = 0; i < len; i++) printf("%02x", data[i]);
    printf("\n");
}

static void cmd_help(void)
{
    printf("Comandi:\n");
    printf("  status                      stato relè e chiavi\n");
    printf("  pubkey <0|1> <hex_der>      registra la chiave pubblica di un telefono\n");
    printf("  pubkey clear <0|1>          rimuove una chiave\n");
    printf("  nonce                       genera un nonce di prova\n");
    printf("  dryrun on|off               simulazione relè (LED invece del pulsante)\n");
    printf("  open                        prova locale dell'impulso\n");
    printf("  otapass <password>          password della rete Casa-OTA (min 8, senza spazi)\n");
    printf("  ota                         avvia l'aggiornamento Wi-Fi\n");
    printf("  reboot                      riavvio\n");
}

static void cmd_status(void)
{
    const esp_app_desc_t *app = esp_app_get_description();
    printf("Versione: %s (%s %s)\n", app->version, app->date, app->time);
    printf("Password OTA: %s\n", ota_has_password() ? "impostata" : "assente");
    printf("Simulazione relè (dryrun): %s\n", relay_is_dry_run() ? "ON" : "OFF");
    for (int slot = 0; slot < KEY_SLOTS; slot++) {
        printf("Chiave %d: %s\n", slot, keys_present(slot) ? "presente" : "assente");
    }
}

static void handle_line(char *line)
{
    char *argv[4] = {0};
    int argc = 0;
    char *tok = strtok(line, " \r\n\t");
    while (tok != NULL && argc < 4) {
        argv[argc++] = tok;
        tok = strtok(NULL, " \r\n\t");
    }
    if (argc == 0) return;

    if (strcmp(argv[0], "help") == 0) {
        cmd_help();
    } else if (strcmp(argv[0], "status") == 0) {
        cmd_status();
    } else if (strcmp(argv[0], "pubkey") == 0 && argc == 3 && strcmp(argv[1], "clear") == 0) {
        int slot = atoi(argv[2]);
        printf(keys_clear(slot) == ESP_OK ? "Chiave %d rimossa\n" : "Errore\n", slot);
    } else if (strcmp(argv[0], "pubkey") == 0 && argc == 3) {
        int slot = atoi(argv[1]);
        uint8_t der[KEY_MAX_LEN];
        size_t len = 0;
        if (!hex_decode(argv[2], der, sizeof der, &len)) {
            printf("Hex non valido\n");
        } else if (keys_set(slot, der, len) == ESP_OK) {
            printf("Chiave %d salvata (%u byte)\n", slot, (unsigned)len);
        } else {
            printf("Errore nel salvataggio\n");
        }
    } else if (strcmp(argv[0], "nonce") == 0) {
        uint8_t nonce[NONCE_LEN];
        verify_nonce_issue(nonce);
        print_hex(nonce, sizeof nonce);
    } else if (strcmp(argv[0], "dryrun") == 0 && argc == 2) {
        relay_set_dry_run(strcmp(argv[1], "on") == 0);
        cmd_status();
    } else if (strcmp(argv[0], "open") == 0) {
        relay_pulse(300);
        printf("Impulso inviato\n");
    } else if (strcmp(argv[0], "otapass") == 0 && argc == 2) {
        printf(ota_set_password(argv[1]) == ESP_OK ? "Password salvata\n"
                                                    : "Errore: servono da 8 a 63 caratteri\n");
    } else if (strcmp(argv[0], "ota") == 0) {
        if (ota_start() != ESP_OK) printf("OTA non avviato\n");
    } else if (strcmp(argv[0], "reboot") == 0) {
        esp_restart();
    } else {
        printf("Comando sconosciuto. Digita help.\n");
    }
}

static void console_task(void *arg)
{
    (void)arg;
    char line[400];
    printf("\nCasa ESP32 pronto. Digita help.\n");
    while (1) {
        if (fgets(line, sizeof line, stdin) != NULL) {
            handle_line(line);
        } else {
            vTaskDelay(pdMS_TO_TICKS(100));
        }
    }
}

void console_start(void)
{
    /* Con il driver installato la lettura è bloccante: le righe lunghe (chiavi) arrivano intere. */
    usb_serial_jtag_driver_config_t cfg = USB_SERIAL_JTAG_DRIVER_CONFIG_DEFAULT();
    cfg.rx_buffer_size = 1024;
    ESP_ERROR_CHECK(usb_serial_jtag_driver_install(&cfg));
    usb_serial_jtag_vfs_set_rx_line_endings(ESP_LINE_ENDINGS_CR);
    usb_serial_jtag_vfs_set_tx_line_endings(ESP_LINE_ENDINGS_CRLF);
    usb_serial_jtag_vfs_use_driver();
    setvbuf(stdin, NULL, _IONBF, 0);

    xTaskCreate(console_task, "console", 4096, NULL, 3, NULL);
}
