1. Removing Ingress
```sh
kubectl delete ingress app-ingress
```
2. Removing Nginx Ingress Controller
```sh
kubectl delete -f https://raw.githubusercontent.com/kubernetes/ingress-nginx/controller-v1.12.0/deploy/static/provider/cloud/deploy.yaml
```
3. Installing Gateway API CRDs
```sh
kubectl apply --server-side -f https://github.com/kubernetes-sigs/gateway-api/releases/download/v1.5.1/standard-install.yaml
kubectl get crd | grep gateway
```
4. Installing NGINX Gateway Fabric
```sh
helm install ngf oci://ghcr.io/nginx/charts/nginx-gateway-fabric \
  --create-namespace \
  -n nginx-gateway \
  --set nginx.service.type=LoadBalancer
  
kubectl get pods -n nginx-gateway
kubectl get gatewayclass  
```
5. Creating Gateway
```sh
kubectl apply -f gateway.yaml

kubectl get gateway
kubectl describe gateway app-gateway
```
6. Creating Routes
```sh
kubectl apply -f httproutes.yaml

kubectl get httproute
kubectl describe httproute app-routes
```
7. Deploying Redis Cache
```sh
kubectl create namespace redis

kubectl apply -n redis -f shared/redis/redis-deployment.yaml

kubectl get pods -n redis -l app=redis
kubectl get svc -n redis redis

kubectl wait -n redis --for=condition=available deployment/redis --timeout=120s
```

8. Validating Redis Cache
```sh
kubectl get pods -n redis -l app=redis

# Exec into it
kubectl exec -it -n redis <pod-name> -- redis-cli

KEYS *              # List all keys
```
9. Deploying Kafka Broker
```sh
kubectl create namespace kafka

kubectl apply -n kafka -f shared/kafka/kafka-deployment.yaml

kubectl get pods -n kafka -l app=kafka
kubectl get svc -n kafka kafka
kubectl get pvc -n kafka

kubectl wait -n kafka --for=condition=ready pod/kafka-0 --timeout=180s
```

10. Validating Kafka Broker
```sh
kubectl logs -n kafka kafka-0 --tail=100

kubectl exec -n kafka kafka-0 -- /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server localhost:9092 \
  --list

kubectl exec -n kafka kafka-0 -- /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server localhost:9092 \
  --create \
  --topic order-topic \
  --partitions 1 \
  --replication-factor 1

kubectl exec -n kafka kafka-0 -- /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server localhost:9092 \
  --describe \
  --topic order-topic
```

11. Connecting to Postgres
```sh
kubectl exec -it -n poc order-postgres-0 -- psql -U orders -d ordersdb
```
12. Testing E-2-E
```sh
kubectl get deployments order-svc notification-service

kubectl wait --for=condition=available deployment/order-svc --timeout=120s
kubectl wait --for=condition=available deployment/notification-service --timeout=120s
```

Check order service logs:
```sh
kubectl logs deployment/order-svc --tail=100
kubectl logs deployment/order-svc -f
```

Check notification service logs:
```sh
kubectl logs deployment/notification-service --tail=100
kubectl logs deployment/notification-service -f
```

Post an order through the order service:
```sh
curl -i -X POST http://localhost:80/api/orders \
  -H "Content-Type: application/json" \
  -d '{"orderId":"order-123","quantity":2}'
```

Verify the order was saved:
```sh
curl -i http://localhost:80/api/orders/order-123
```

---------------------
