#!/bin/bash
# Decompresses the samples from BwryProtocolTest.writesLzoSamples with real liblzo2 and compares.
# Run in Linux/WSL after `./gradlew test`: scripts/lzo-check.sh app/build/lzo-check
set -euo pipefail
dir=$1
cat > /tmp/lzocheck.c <<'C'
#include <lzo/lzo1x.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
static unsigned char *slurp(const char *p, long *n) {
    FILE *f = fopen(p, "rb"); if (!f) { perror(p); exit(2); }
    fseek(f, 0, SEEK_END); *n = ftell(f); rewind(f);
    unsigned char *b = malloc(*n); fread(b, 1, *n, f); fclose(f); return b;
}
int main(int c, char **v) {
    long rn, zn; unsigned char *raw = slurp(v[1], &rn), *z = slurp(v[2], &zn);
    unsigned char out[8192]; lzo_uint on = sizeof out;
    if (lzo_init() != LZO_E_OK) return 3;
    int r = lzo1x_decompress_safe(z, zn, out, &on, NULL);
    if (r != LZO_E_OK || (long)on != rn || memcmp(out, raw, rn)) { printf("FAIL %s r=%d len=%lu\n", v[1], r, (unsigned long)on); return 1; }
    return 0;
}
C
gcc ${CFLAGS:-} /tmp/lzocheck.c -o /tmp/lzocheck ${LDFLAGS:-} -llzo2
n=0
for raw in "$dir"/*.raw; do /tmp/lzocheck "$raw" "${raw%.raw}.lzo"; n=$((n+1)); done
echo "OK $n samples"
