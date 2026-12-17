# Purble Place Android Recomp v1.0.1 (source-only)

The local Android build fixes missing sound effects. It gives the audio engine
a duration that preserves a full PCM buffer after the guest's float conversion,
keeps duplicated DirectSound buffers attached to the same writable PCM storage,
and falls back to the matching original data entry for two Purble Shop effects
when their original filename lookup misses.

This snapshot publishes the independent PCM duration routine and a synthetic
regression test. It does not include the original game, its sounds, the full
private runtime, or an APK. The snapshot alone is not installable.

Host verification on the local build exercised all 174 source sounds in the
port's media reader. The public test uses synthetic sizes and sample rates and
requires no game assets:

    cc -std=c11 -O2 -Wall -Wextra -Werror native/purble_pcm_duration_test.c -o duration-test
    ./duration-test

The local APK's manifest reports Android 8.0 or later, OpenGL ES 3,
`arm64-v8a`, and `armeabi-v7a`. These are package checks, not new gameplay
or device compatibility claims.
