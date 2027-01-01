#pragma once

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#define NONCE_LEN 16

/* Genera un nuovo nonce casuale, lo memorizza e lo copia in out. */
void verify_nonce_issue(uint8_t out[NONCE_LEN]);

/*
 * Verifica il comando: la firma ECDSA P-256 (DER) deve coprire nonce || cmd
 * ed essere valida per una delle chiavi autorizzate.
 * Il nonce è monouso e scade dopo 30 secondi.
 */
bool verify_command(const uint8_t *cmd, size_t cmd_len, const uint8_t *sig, size_t sig_len);
