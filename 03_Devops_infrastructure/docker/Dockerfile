FROM nginx:1.27-alpine

COPY configs/nginx/paytabs-portal.conf /etc/nginx/conf.d/default.conf
COPY configs/nginx/index.html /var/www/paytabs-portal/html/index.html

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
  CMD wget -qO- http://localhost/health || exit 1
