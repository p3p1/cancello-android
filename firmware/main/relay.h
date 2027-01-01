#pragma once

#include <stdbool.h>

/* GPIO verso l'optoaccoppiatore del pulsante del telecomando */
#define RELAY_GPIO 4
/* LED di bordo della Super Mini (attivo basso: verificare sulla propria board) */
#define LED_GPIO 8

void relay_init(void);

/* Simula la pressione del pulsante per ms millisecondi (non bloccante). */
void relay_pulse(int ms);

/* ON di default: in simulazione si accende solo il LED, il telecomando non viene toccato. */
void relay_set_dry_run(bool on);
bool relay_is_dry_run(void);
