# HW6. Инфраструктурные паттерны

User Service пишет JSON в stdout. Fluent Bit собирает логи контейнеров с нод, добавляет метаданные Kubernetes и отправляет записи в ежедневные индексы `fluent-bit-logs-YYYY.MM.DD`. Kibana использует эти индексы для поиска и визуализации.

## Установка в Minikube

Понадобятся Docker, Minikube, kubectl, Helm, Maven, JDK 21, curl, jq и OpenSSL. Elasticsearch, Kibana и Fluent Bit устанавливаются в `logging`. Приложение, PostgreSQL и Job миграций устанавливаются в `otus-msa`. Конфигурация Elasticsearch рассчитана на локальный стенд с одним узлом и отключённой аутентификацией.

Выполняйте команды из корня репозитория. Для HW6 используется отдельный профиль Minikube `hw6`. Пример собирает образ для Apple Silicon. Если узел Minikube использует AMD64, передайте `-Djib.from.platforms=linux/amd64`.

```bash
minikube start -p hw6 --driver=docker --container-runtime=containerd \
  --cpus=3 --memory=6144 --keep-context

(cd user-service && mvn -DskipTests compile jib:buildTar \
  -Djib.from.image=eclipse-temurin:21-jre \
  -Djib.from.platforms=linux/arm64 \
  -Djib.to.image=otus/user-service:hw6 \
  -Djib.outputPaths.tar=target/jib-image-hw6.tar)
minikube -p hw6 image load user-service/target/jib-image-hw6.tar
```

Создайте оба namespace и установите EFK.

```bash
kubectl --context hw6 apply -f k8s/namespaces.yaml
kubectl --context hw6 apply -f k8s/efk
kubectl --context hw6 -n logging rollout status statefulset/elasticsearch --timeout=10m
kubectl --context hw6 -n logging rollout status deployment/kibana --timeout=10m
kubectl --context hw6 -n logging rollout status daemonset/fluent-bit --timeout=10m
```

Создайте Secret один раз при первой установке и установите PostgreSQL из Helm-чарта. Дождитесь завершения миграций перед запуском приложения.

```bash
kubectl --context hw6 -n otus-msa create secret generic user-service-db \
  --from-literal=DB_USERNAME=user_service \
  --from-literal=DB_PASSWORD="$(openssl rand -hex 24)"
helm upgrade --install user-service-postgres postgres \
  --repo https://groundhog2k.github.io/helm-charts/ --version 1.5.13 \
  --kube-context hw6 --namespace otus-msa \
  -f helm/postgres/values.yaml --wait --timeout 10m
kubectl --context hw6 apply -f k8s/user-service/configmap.yaml
kubectl --context hw6 apply -f k8s/user-service/migration-job.yaml
kubectl --context hw6 -n otus-msa wait --for=condition=complete \
  job/user-service-migrations --timeout=5m
kubectl --context hw6 apply -f k8s/user-service/deployment.yaml
kubectl --context hw6 -n otus-msa rollout status deployment/user-service --timeout=5m
```

Для доступа к Kibana откройте выведенный URL. Команда проброса порта приложения выполняется в отдельном терминале.

```bash
minikube -p hw6 -n logging service kibana --url
kubectl --context hw6 -n otus-msa port-forward deployment/user-service 18086:8080
```

## Генерация логов

Выполните CRUD-запросы с синтетическими данными. Операции создания, чтения, обновления и удаления возвращают `200`. GET удалённого пользователя возвращает `404`, POST с пустым объектом возвращает `400`.

```bash
API=http://127.0.0.1:18086/user-service/api/users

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

Для проверки `ERROR` временно остановите PostgreSQL в локальном `hw6`. Проброс порта напрямую к поду приложения позволяет получить HTTP `500` даже во время сбоя проверки готовности.

```bash
kubectl --context hw6 -n otus-msa scale statefulset/user-service-postgres --replicas=0
kubectl --context hw6 -n otus-msa wait --for=delete pod/user-service-postgres-0 --timeout=2m
curl -i --max-time 55 "$API"
kubectl --context hw6 -n otus-msa scale statefulset/user-service-postgres --replicas=1
kubectl --context hw6 -n otus-msa rollout status statefulset/user-service-postgres --timeout=5m
curl -i "$API"
```

Для записи события остановки приложения воспользуйтесь `kubectl --context hw6 -n otus-msa rollout restart deployment/user-service`.

## Поиск и визуализация в Kibana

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

### Скриншоты

- [Data View с шаблоном индексов и временным полем](docs/kibana/data-view.png)
- [Discover с событиями INFO, WARN и ERROR](docs/kibana/discover.png)
- [Гистограмма количества записей по уровню за час](docs/kibana/log-levels.png)
