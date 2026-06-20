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
9. Connecting to Postgres
```sh
kubectl exec -it -n poc order-postgres-0 -- psql -U orders -d ordersdb
```
10. Testing E-2-E

---------------------
