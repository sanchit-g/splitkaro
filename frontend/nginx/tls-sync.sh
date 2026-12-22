#!/bin/sh
# Puts the best certificate available where nginx reads it: Let's Encrypt's if there is one,
# otherwise a self-signed placeholder. nginx will not start without a certificate, and
# Let's Encrypt will not issue one until nginx is up to answer its challenge.
# Prints "changed" when nginx needs a reload.
set -eu

issued="/etc/letsencrypt/live/${DOMAIN}"
tls=/etc/nginx/tls
mkdir -p "$tls"

if [ -f "$issued/fullchain.pem" ] && [ -f "$issued/privkey.pem" ]; then
    if ! cmp -s "$issued/fullchain.pem" "$tls/fullchain.pem"; then
        cp "$issued/privkey.pem" "$tls/privkey.pem"
        cp "$issued/fullchain.pem" "$tls/fullchain.pem"
        echo changed
    fi
elif [ ! -f "$tls/fullchain.pem" ]; then
    openssl req -x509 -newkey rsa:2048 -nodes -days 30 -subj "/CN=${DOMAIN}" \
        -addext "subjectAltName=DNS:${DOMAIN}" \
        -keyout "$tls/privkey.pem" -out "$tls/fullchain.pem" 2>/dev/null
    echo changed
fi
chmod 600 "$tls/privkey.pem"
