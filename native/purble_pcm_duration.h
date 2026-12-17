#ifndef PURBLE_PCM_DURATION_H
#define PURBLE_PCM_DURATION_H

#include <stdint.h>

/*
 * Source snapshot of the PCM-header timing fix. The audio client converts
 * 100-ns ticks to float seconds before deriving a buffer size. Choose the
 * first tick that round-trips to the full byte count. Do not use this for
 * per-sample timestamps or seeking, which keep ordinary floor semantics.
 *
 * The adapter permits 8–96 kHz, one or two channels, 16-bit PCM, a byte
 * count divisible by one frame, and at most 16 MiB of decoded audio.
 */
static inline uint64_t purble_pcm_header_duration(uint32_t bytes,
                                                  uint32_t sample_rate,
                                                  uint32_t channels)
{
    if (sample_rate < 8000u || sample_rate > 96000u ||
        (channels != 1u && channels != 2u) || !bytes ||
        bytes > 16777216u || bytes % (2u * channels))
        return 0;

    const uint32_t rate = sample_rate * channels * 2u;
    const uint64_t start = (uint64_t)bytes * 10000000u / rate;
    const uint64_t limit = ((uint64_t)bytes + 1u) * 10000000u / rate;
    for (uint64_t tick = start; tick < limit; ++tick) {
        const float seconds = (float)((double)tick / 10000000.0);
        const uint64_t requested = (uint64_t)((double)seconds * rate);
        if (requested == bytes)
            return tick;
        if (requested > bytes)
            break;
    }
    return start;
}

#endif
