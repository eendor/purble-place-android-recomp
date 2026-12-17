#include "purble_pcm_duration.h"

#include <assert.h>
#include <stdio.h>

static uint64_t requested(uint64_t ticks, uint32_t byte_rate)
{
    float seconds = (float)((double)ticks / 10000000.0);
    return (uint64_t)((double)seconds * byte_rate);
}

int main(void)
{
    const uint32_t rates[] = {8000u, 22050u, 44100u, 48000u, 96000u};
    unsigned premature = 0;
    for (unsigned i = 0; i < sizeof rates / sizeof *rates; i++) {
        for (uint32_t channels = 1; channels <= 2; ++channels) {
            const uint32_t byte_rate = rates[i] * channels * 2u;
            for (uint32_t frames = 1; frames <= 4096; ++frames) {
                const uint32_t bytes = frames * channels * 2u;
                const uint64_t floor = (uint64_t)bytes * 10000000u / byte_rate;
                const uint64_t tick = purble_pcm_header_duration(bytes, rates[i], channels);
                premature += requested(floor, byte_rate) < bytes;
                assert(tick >= floor);
                assert(requested(tick, byte_rate) == bytes);
                assert(tick == floor || requested(tick - 1u, byte_rate) < bytes);
            }
        }
    }
    assert(premature > 0);
    assert(purble_pcm_header_duration(1u, 44100u, 2u) == 0u);
    assert(purble_pcm_header_duration(4u, 0u, 2u) == 0u);
    printf("PASS: 40960 synthetic PCM headers; %u floor-only undershoots\n", premature);
}
