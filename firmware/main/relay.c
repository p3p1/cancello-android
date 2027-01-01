#include "relay.h"
#include <stdint.h>
#include "driver/gpio.h"
#include "freertos/FreeRTOS.h"
#include "freertos/task.h"
#include "nvs.h"

static bool s_dry_run = true;

static void pulse_task(void *arg)
{
    int ms = (int)(intptr_t)arg;
    if (s_dry_run) {
        gpio_set_level(LED_GPIO, 0);
        vTaskDelay(pdMS_TO_TICKS(ms));
        gpio_set_level(LED_GPIO, 1);
    } else {
        gpio_set_level(RELAY_GPIO, 1);
        vTaskDelay(pdMS_TO_TICKS(ms));
        gpio_set_level(RELAY_GPIO, 0);
    }
    vTaskDelete(NULL);
}

void relay_init(void)
{
    gpio_config_t io = {
        .pin_bit_mask = (1ULL << RELAY_GPIO) | (1ULL << LED_GPIO),
        .mode = GPIO_MODE_OUTPUT,
        .pull_up_en = GPIO_PULLUP_DISABLE,
        .pull_down_en = GPIO_PULLDOWN_DISABLE,
        .intr_type = GPIO_INTR_DISABLE,
    };
    gpio_config(&io);
    gpio_set_level(RELAY_GPIO, 0);
    gpio_set_level(LED_GPIO, 1);

    /* La scelta dryrun sopravvive a riavvii e cali di tensione; senza valore salvato resta ON. */
    nvs_handle_t h;
    uint8_t value = 1;
    if (nvs_open("relay", NVS_READONLY, &h) == ESP_OK) {
        nvs_get_u8(h, "dry", &value);
        nvs_close(h);
    }
    s_dry_run = value != 0;
}

void relay_pulse(int ms)
{
    xTaskCreate(pulse_task, "relay_pulse", 2048, (void *)(intptr_t)ms, 5, NULL);
}

void relay_set_dry_run(bool on)
{
    s_dry_run = on;
    nvs_handle_t h;
    if (nvs_open("relay", NVS_READWRITE, &h) == ESP_OK) {
        nvs_set_u8(h, "dry", on ? 1 : 0);
        nvs_commit(h);
        nvs_close(h);
    }
}

bool relay_is_dry_run(void)
{
    return s_dry_run;
}
