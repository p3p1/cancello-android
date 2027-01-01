#include "keys.h"
#include "esp_log.h"
#include "nvs.h"

static const char *TAG = "keys";
static const char *NVS_NS = "keys";
static const char *NVS_NAMES[KEY_SLOTS] = {"k0", "k1"};

void keys_init(void)
{
    for (int slot = 0; slot < KEY_SLOTS; slot++) {
        ESP_LOGI(TAG, "Chiave %d: %s", slot, keys_present(slot) ? "presente" : "assente");
    }
}

esp_err_t keys_set(int slot, const uint8_t *der, size_t len)
{
    if (slot < 0 || slot >= KEY_SLOTS || len == 0 || len > KEY_MAX_LEN) {
        return ESP_ERR_INVALID_ARG;
    }
    nvs_handle_t h;
    esp_err_t err = nvs_open(NVS_NS, NVS_READWRITE, &h);
    if (err != ESP_OK) {
        return err;
    }
    err = nvs_set_blob(h, NVS_NAMES[slot], der, len);
    if (err == ESP_OK) {
        err = nvs_commit(h);
    }
    nvs_close(h);
    return err;
}

esp_err_t keys_clear(int slot)
{
    if (slot < 0 || slot >= KEY_SLOTS) {
        return ESP_ERR_INVALID_ARG;
    }
    nvs_handle_t h;
    esp_err_t err = nvs_open(NVS_NS, NVS_READWRITE, &h);
    if (err != ESP_OK) {
        return err;
    }
    err = nvs_erase_key(h, NVS_NAMES[slot]);
    if (err == ESP_OK) {
        err = nvs_commit(h);
    }
    nvs_close(h);
    return err;
}

bool keys_get(int slot, uint8_t *out, size_t *len)
{
    if (slot < 0 || slot >= KEY_SLOTS) {
        return false;
    }
    nvs_handle_t h;
    if (nvs_open(NVS_NS, NVS_READONLY, &h) != ESP_OK) {
        return false;
    }
    size_t l = *len;
    esp_err_t err = nvs_get_blob(h, NVS_NAMES[slot], out, &l);
    nvs_close(h);
    if (err != ESP_OK) {
        return false;
    }
    *len = l;
    return true;
}

bool keys_present(int slot)
{
    uint8_t tmp[KEY_MAX_LEN];
    size_t len = sizeof tmp;
    return keys_get(slot, tmp, &len);
}
