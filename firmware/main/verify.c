#include "verify.h"
#include <string.h>
#include "esp_log.h"
#include "esp_random.h"
#include "esp_timer.h"
#include "mbedtls/pk.h"
#include "mbedtls/sha256.h"
#include "keys.h"

static const char *TAG = "verify";

#define NONCE_TTL_US (30LL * 1000000LL)
#define FAIL_WINDOW_US (60LL * 1000000LL)
#define MAX_FAILS 5
#define MAX_CMD_LEN 16
#define MAX_SIG_LEN 80

static uint8_t s_nonce[NONCE_LEN];
static bool s_nonce_valid = false;
static int64_t s_nonce_t0 = 0;
static int s_fails = 0;
static int64_t s_fail_t0 = 0;

static void register_fail(int64_t now)
{
    if (s_fails == 0) {
        s_fail_t0 = now;
    }
    s_fails++;
}

void verify_nonce_issue(uint8_t out[NONCE_LEN])
{
    esp_fill_random(s_nonce, NONCE_LEN);
    s_nonce_valid = true;
    s_nonce_t0 = esp_timer_get_time();
    memcpy(out, s_nonce, NONCE_LEN);
}

bool verify_command(const uint8_t *cmd, size_t cmd_len, const uint8_t *sig, size_t sig_len)
{
    int64_t now = esp_timer_get_time();

    if (s_fails > 0 && now - s_fail_t0 > FAIL_WINDOW_US) {
        s_fails = 0;
    }
    if (s_fails >= MAX_FAILS) {
        ESP_LOGW(TAG, "Troppi tentativi falliti: attendere");
        return false;
    }
    if (!s_nonce_valid || now - s_nonce_t0 > NONCE_TTL_US ||
        cmd_len > MAX_CMD_LEN || sig_len == 0 || sig_len > MAX_SIG_LEN) {
        register_fail(now);
        return false;
    }

    /* Il nonce si consuma anche se la firma è sbagliata: niente replay */
    s_nonce_valid = false;

    uint8_t msg[NONCE_LEN + MAX_CMD_LEN];
    memcpy(msg, s_nonce, NONCE_LEN);
    memcpy(msg + NONCE_LEN, cmd, cmd_len);

    uint8_t hash[32];
    mbedtls_sha256(msg, NONCE_LEN + cmd_len, hash, 0);

    for (int slot = 0; slot < KEY_SLOTS; slot++) {
        uint8_t der[KEY_MAX_LEN];
        size_t der_len = sizeof der;
        if (!keys_get(slot, der, &der_len)) {
            continue;
        }
        mbedtls_pk_context pk;
        mbedtls_pk_init(&pk);
        bool ok = mbedtls_pk_parse_public_key(&pk, der, der_len) == 0 &&
                  mbedtls_pk_verify(&pk, MBEDTLS_MD_SHA256, hash, sizeof hash, sig, sig_len) == 0;
        mbedtls_pk_free(&pk);
        if (ok) {
            s_fails = 0;
            return true;
        }
    }

    register_fail(now);
    return false;
}
