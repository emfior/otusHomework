# HW7. Аутентификация и BFF

Публичный API доступен на `https://arch.homework/api`. Инструкция для предыдущей работы находится в ветке `HW6`.

## Архитектура

![Схема взаимодействия клиента, Traefik, BFF, user-service и PostgreSQL](docs/hw7-architecture.svg)

Traefik завершает TLS и передаёт запросы `/api` в BFF. Клиент получает cookie `BFFSESSION` с флагами `HttpOnly`, `Secure` и `SameSite=Lax`. BFF проверяет CSRF для `POST` и `PUT`, хранит JWT в серверной сессии и передаёт его в `user-service` для запросов профиля. После входа и выхода клиент получает новый CSRF-токен через `GET /api/auth/csrf`.

`user-service` сохраняет профиль и хеш пароля Argon2id одной транзакцией. При входе он выдаёт JWT на 15 минут. При чтении и обновлении профиля сервис проверяет подпись, срок действия, `iss`, `aud` и совпадение `sub` с UUID в URL. Отсутствующий или недействительный JWT даёт `401`, чужой UUID — `403`.

BFF, `user-service` и PostgreSQL разворачиваются в namespace `otus-msa`. Сессии BFF хранятся в памяти одной реплики. Перезапуск BFF завершает активные сессии.

## Установка в Minikube

Понадобятся Docker, Minikube 1.39 или новее, kubectl, Helm, Maven, JDK 21, curl и OpenSSL 3 или новее. Выполняйте команды из корня репозитория.

### Профиль и Traefik

Для HW7 используется профиль `hw7` и порт 443 на `127.0.0.1`. Профиль `hw6` может одновременно обслуживать порт 80.

```bash
minikube start -p hw7 --driver=docker --container-runtime=containerd \
  --cpus=3 --memory=6144 --keep-context --ports=127.0.0.1:443:443
minikube -p hw7 addons enable traefik
kubectl --context hw7 create namespace otus-msa
```

### Образы

Сборка создаёт локальные tar-архивы с тегами `otus/user-service:hw7` и `otus/bff:hw7`. В примере указан `linux/arm64` для Apple Silicon. Для узла AMD64 задайте `linux/amd64` в обеих командах.

```bash
(cd user-service && mvn -DskipTests compile jib:buildTar \
  -Djib.from.image=eclipse-temurin:21-jre \
  -Djib.from.platforms=linux/arm64 \
  -Djib.to.image=otus/user-service:hw7 \
  -Djib.outputPaths.tar=target/jib-image-hw7.tar)
(cd bff && mvn -DskipTests compile jib:buildTar \
  -Djib.from.image=eclipse-temurin:21-jre \
  -Djib.from.platforms=linux/arm64 \
  -Djib.to.image=otus/bff:hw7 \
  -Djib.outputPaths.tar=target/jib-image-hw7.tar)

minikube -p hw7 image load user-service/target/jib-image-hw7.tar
minikube -p hw7 image load bff/target/jib-image-hw7.tar
```

### JWT, TLS и PostgreSQL

При первой установке создайте секреты в `otus-msa`. `HW7_TLS_DIR` указывает на локальный каталог с закрытым ключом и самоподписанным сертификатом для `arch.homework`. Сохраните путь к сертификату для проверки HTTPS.

```bash
HW7_TLS_DIR=$(mktemp -d)
openssl req -x509 -newkey rsa:2048 -noenc -sha256 -days 90 \
  -subj '/CN=arch.homework' -addext 'subjectAltName=DNS:arch.homework' \
  -keyout "$HW7_TLS_DIR/tls.key" -out "$HW7_TLS_DIR/tls.crt"
kubectl --context hw7 -n otus-msa create secret tls arch-homework-tls \
  --cert="$HW7_TLS_DIR/tls.crt" --key="$HW7_TLS_DIR/tls.key"

openssl rand -base64 32 | tr -d '\n' > "$HW7_TLS_DIR/jwt-secret"
kubectl --context hw7 -n otus-msa create secret generic user-service-jwt \
  --from-file=AUTH_JWT_SECRET="$HW7_TLS_DIR/jwt-secret"

kubectl --context hw7 -n otus-msa create secret generic user-service-db \
  --from-literal=DB_USERNAME=user_service \
  --from-literal=DB_PASSWORD="$(openssl rand -hex 24)"
helm upgrade --install user-service-postgres postgres \
  --repo https://groundhog2k.github.io/helm-charts/ --version 1.5.13 \
  --kube-context hw7 --namespace otus-msa \
  -f helm/postgres/values.yaml --wait --timeout 10m
```

### Приложение

Чарт `user-service` запускает Liquibase Job перед установкой или обновлением. Чарт `bff` создаёт Traefik Ingress для `https://arch.homework/api`.

```bash
helm upgrade --install user-service ./helm/user-service \
  --kube-context hw7 --namespace otus-msa --wait --timeout 5m
helm upgrade --install bff ./helm/bff \
  --kube-context hw7 --namespace otus-msa --wait --timeout 5m
```

### Доступ к API

Для клиента на той же машине добавьте в `/etc/hosts` запись `127.0.0.1 arch.homework`. При проверке с `curl` можно указать адрес прямо в команде. Успешный запрос возвращает `HTTP 200`.

```bash
curl --fail --silent --show-error --output /dev/null --write-out 'HTTP %{http_code}\n' \
  --resolve arch.homework:443:127.0.0.1 \
  --cacert "$HW7_TLS_DIR/tls.crt" https://arch.homework/api/auth/csrf
```
