#ifndef AFBN_MAME_SAF_IO_H
#define AFBN_MAME_SAF_IO_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/**
 * C-compatible Android Storage Access Framework (SAF) file descriptor bridge.
 * Allows MAME 0.139 osd_open() / fileio.c to read original ZIP/CHD archives
 * directly via duplicated POSIX file descriptors without decompressing files.
 */
int afbn_saf_register_fd(const char* rom_key, int saf_fd);
int afbn_saf_dup_fd(const char* rom_key);
int afbn_saf_has_fd(const char* rom_key);
void afbn_saf_unregister_fd(const char* rom_key);
void afbn_saf_clear_all(void);

#ifdef __cplusplus
}
#endif

#endif /* AFBN_MAME_SAF_IO_H */
