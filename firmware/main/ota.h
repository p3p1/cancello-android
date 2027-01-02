#pragma once

#include <stdbool.h>
#include "esp_err.h"

/*
 * Aggiornamento via Wi-Fi: l'ESP32 crea la rete "Casa-OTA" per 5 minuti e
 * accetta il file dalla pagina http://192.168.4.1
 * Si avvia tenendo premuto BOOT per 3 secondi, oppure dal comando "ota".
 */
void ota_init(void);
esp_err_t ota_start(void);
esp_err_t ota_set_password(const char *password);
bool ota_has_password(void);
