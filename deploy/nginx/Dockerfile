FROM nginx:stable-alpine-slim
RUN apk upgrade --no-cache && rm -f /etc/nginx/conf.d/default.conf
COPY judge.conf.template /etc/nginx/templates/judge.conf.template
ENV NGINX_ENVSUBST_FILTER="^JUDGE_"
