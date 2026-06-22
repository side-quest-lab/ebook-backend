FROM quay.io/keycloak/keycloak:26.5

ENV KC_HEALTH_ENABLED=true
ENV KC_METRICS_ENABLED=true
ENV KC_FEATURES=token-exchange
ENV KC_DB=postgres
ENV KC_HTTP_ENABLED=true

COPY realm-export.json /tmp/realm-export.json
USER root

ARG KEYCLOAK_CREDENTIALS_SECRET
RUN --mount=type=secret,id=kc_env,required=false \
    SECRET=${KEYCLOAK_CREDENTIALS_SECRET:-$(grep '^KEYCLOAK_CREDENTIALS_SECRET=' /run/secrets/kc_env 2>/dev/null | cut -d= -f2)} \
    && mkdir -p /opt/keycloak/data/import \
    && sed "s/[*]\{10\}/${SECRET}/g" /tmp/realm-export.json > /opt/keycloak/data/import/realm-export.json

USER 1000

RUN /opt/keycloak/bin/kc.sh build

ENTRYPOINT ["/opt/keycloak/bin/kc.sh"]
CMD ["start", "--optimized", "--import-realm"]
