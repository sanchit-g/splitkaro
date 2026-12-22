#!/bin/sh
# Runs before nginx: makes sure a certificate exists, then keeps watching for a renewed one.
set -eu

tls-sync >/dev/null

(
    while sleep 3600; do
        if [ "$(tls-sync)" = changed ]; then
            nginx -s reload
        fi
    done
) &
