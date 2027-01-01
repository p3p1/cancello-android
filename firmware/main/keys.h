#pragma once

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>
#include "esp_err.h"

/* Due slot: una chiave pubblica per ciascun telefono autorizzato (SPKI DER, P-256). */
#define KEY_SLOTS 2
#define KEY_MAX_LEN 128

void keys_init(void);
esp_err_t keys_set(int slot, const uint8_t *der, size_t len);
esp_err_t keys_clear(int slot);
bool keys_get(int slot, uint8_t *out, size_t *len);
bool keys_present(int slot);
