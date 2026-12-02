# HW6. Инфраструктурные паттерны

REST API пользователей доступен по адресу `http://arch.homework/user-service/api/users`.

## Установка в Minikube

Понадобятся Docker, Minikube 1.39 или новее, kubectl, Helm, Maven, JDK 21, curl и OpenSSL.

### Кластер и образ

Выполняйте команды из корня репозитория. Для HW6 используется отдельный профиль Minikube `hw6`. Пример собирает образ для Apple Silicon. Если узел Minikube использует AMD64, передайте `-Djib.from.platforms=linux/amd64`.

```bash
minikube start -p hw6 --driver=docker --container-runtime=containerd \
  --cpus=3 --memory=6144 --keep-context --ports=127.0.0.1:80:80
minikube -p hw6 addons enable traefik
kubectl --context hw6 apply -f k8s/namespaces.yaml

(cd user-service && mvn -DskipTests compile jib:buildTar \
  -Djib.from.image=eclipse-temurin:21-jre \
  -Djib.from.platforms=linux/arm64 \
  -Djib.to.image=otus/user-service:hw6 \
  -Djib.outputPaths.tar=target/jib-image-hw6.tar)
minikube -p hw6 image load user-service/target/jib-image-hw6.tar
```

### PostgreSQL

Создайте Secret один раз при первой установке и установите PostgreSQL из Helm-чарта.

```bash
kubectl --context hw6 -n otus-msa create secret generic user-service-db \
  --from-literal=DB_USERNAME=user_service \
  --from-literal=DB_PASSWORD="$(openssl rand -hex 24)"
helm upgrade --install user-service-postgres postgres \
  --repo https://groundhog2k.github.io/helm-charts/ --version 1.5.13 \
  --kube-context hw6 --namespace otus-msa \
  -f helm/postgres/values.yaml --wait --timeout 10m
```

После установки PostgreSQL выберите один из двух способов запуска приложения.

### Приложение из манифестов

Примените ConfigMap и Liquibase Job.

```bash
kubectl --context hw6 apply -f k8s/user-service/configmap.yaml
kubectl --context hw6 apply -f k8s/user-service/migration-job.yaml
kubectl --context hw6 -n otus-msa wait --for=condition=complete \
  job/user-service-migrations --timeout=5m
```

После успешного завершения Job примените Deployment, Service и Ingress.

```bash
kubectl --context hw6 apply -f k8s/user-service/deployment.yaml \
  -f k8s/user-service/ingress.yaml
kubectl --context hw6 -n otus-msa rollout status deployment/user-service --timeout=5m
```

### Приложение через Helm

После шагов «Кластер и образ» и «PostgreSQL» установите [Helm-чарт приложения](helm/user-service). Если в `hw6` уже развёрнуто приложение из манифестов, освободите порт 80 командой `minikube -p hw6 stop` и повторите подготовку для нового профиля, например `hw6-helm`. Укажите его в параметрах `-p`, `--context` и `--kube-context`.

```bash
helm upgrade --install user-service ./helm/user-service \
  --kube-context hw6 --namespace otus-msa --wait --timeout 5m
```

Helm запускает Liquibase Job перед установкой и обновлением приложения. При ошибке миграции вывод доступен через `kubectl --context hw6 -n otus-msa logs job/user-service-migration`. Образ, JDBC URL, имя существующего Secret и настройки Ingress задаются в [values.yaml](helm/user-service/values.yaml).

### Доступ к API

На компьютере, с которого отправляете запросы, добавьте или обновите запись для `arch.homework` в `/etc/hosts`.

```text
127.0.0.1 arch.homework
```

Если профиль `hw6` был создан без публикации порта 80, запустите `minikube -p hw6 tunnel --bind-address 127.0.0.1` в отдельном терминале на macOS. На Linux используйте в `/etc/hosts` адрес из `minikube -p hw6 ip`.

Дождитесь HTTP `200` от Ingress. Сразу после готовности приложения Traefik может вернуть `503`, пока обновляет список эндпоинтов.

```bash
curl --fail --include --retry 5 --retry-delay 1 \
  http://arch.homework/user-service/api/users
```

## Проверка CRUD в Newman

Импортируйте [Postman-коллекцию](postman/user-service.postman_collection.json) или запустите её из корня репозитория. Коллекция обращается к `http://arch.homework`, сохраняет UUID из ответа на POST и проверяет, что изменения видны при повторном чтении, а после удаления GET возвращает `404`.

```bash
newman run postman/user-service.postman_collection.json
```

[Вывод Newman на `hw6`](docs/newman-hw6.txt) содержит 6 запросов и 11 проверок без ошибок.

## Логирование в Kibana

User Service пишет JSON в stdout. Fluent Bit собирает логи контейнеров с нод, добавляет метаданные Kubernetes и отправляет записи в ежедневные индексы `fluent-bit-logs-YYYY.MM.DD`. Kibana использует эти индексы для поиска и визуализации.

Для демонстрации логирования установите EFK в namespace `logging`. Конфигурация Elasticsearch рассчитана на локальный стенд с одним узлом и отключённой аутентификацией. Для примеров ниже понадобится `jq`.

```bash
kubectl --context hw6 apply -f k8s/efk
kubectl --context hw6 -n logging rollout status statefulset/elasticsearch --timeout=10m
kubectl --context hw6 -n logging rollout status deployment/kibana --timeout=10m
kubectl --context hw6 -n logging rollout status daemonset/fluent-bit --timeout=10m
minikube -p hw6 -n logging service kibana --url
```

### Генерация логов

Выполните CRUD-запросы с синтетическими данными. Операции создания, чтения, обновления и удаления возвращают `200`. GET удалённого пользователя возвращает `404`, POST с пустым объектом возвращает `400`.

```bash
API=http://arch.homework/user-service/api/users

USER_ID=$(curl -fsS -H 'Content-Type: application/json' \
  -d '{"email":"log-demo@example.test","firstName":"Log","lastName":"Demo","gender":true}' \
  "$API" | jq -er '.id')
curl -i "$API"
curl -i "$API/$USER_ID"
curl -i -X PUT -H 'Content-Type: application/json' \
  -d '{"email":"log-demo@example.test","firstName":"Updated","lastName":"Demo","gender":true}' \
  "$API/$USER_ID"
curl -i -X DELETE "$API/$USER_ID"
curl -i "$API/$USER_ID"
curl -i -H 'Content-Type: application/json' -d '{}' "$API"
```

Для проверки `ERROR` запустите проброс порта напрямую к поду приложения в отдельном терминале. Это позволяет получить HTTP `500` даже во время сбоя проверки готовности.

```bash
kubectl --context hw6 -n otus-msa port-forward deployment/user-service 18086:8080
```

Временно остановите PostgreSQL в локальном `hw6`.

```bash
kubectl --context hw6 -n otus-msa scale statefulset/user-service-postgres --replicas=0
kubectl --context hw6 -n otus-msa wait --for=delete pod/user-service-postgres-0 --timeout=2m
curl -i --max-time 55 http://127.0.0.1:18086/user-service/api/users
kubectl --context hw6 -n otus-msa scale statefulset/user-service-postgres --replicas=1
kubectl --context hw6 -n otus-msa rollout status statefulset/user-service-postgres --timeout=5m
curl -i "$API"
```

Для записи события остановки приложения воспользуйтесь `kubectl --context hw6 -n otus-msa rollout restart deployment/user-service`.

### Поиск и визуализация в Kibana

1. В **Stack Management → Data Views** создайте Data View с шаблоном `fluent-bit-logs-*` и временным полем `@timestamp`.
2. В **Discover** выберите этот Data View и установите период, включающий проверку. Добавьте колонки `level`, `event`, `http_method`, `http_path`, `user_id` и `kubernetes.pod_name`.
3. Для гистограммы в **Lens** выберите вертикальные столбцы. На горизонтальной оси используйте гистограмму по `@timestamp`, на вертикальной — количество записей, для разбивки — `level.keyword`. Установите период **Last 1 hour**.

На стенде HW5 были сохранены сессия Discover **HW5 — User Service events** и визуализация Lens **HW5 — User Service logs by level**.

| Что найти | KQL |
| --- | --- |
| Логи сервиса | `service: "user-service"` |
| Ошибки и предупреждения | `service: "user-service" AND level: (WARN OR ERROR)` |
| Операции с одним пользователем | `service: "user-service" AND user_id: "<USER_ID>"` |
| Запуск и завершение миграций | `service: "user-service" AND event: (migration_started OR migration_completed)` |
| События для скриншотов Discover и Lens | `service: "user-service" AND event: * AND NOT (event: http_request OR http_path: "/actuator/health")` |

#### Скриншоты

- [Data View с шаблоном индексов и временным полем](docs/kibana/data-view.png)
- [Discover с событиями INFO, WARN и ERROR](docs/kibana/discover.png)
- [Гистограмма количества записей по уровню за час](docs/kibana/log-levels.png)
