FROM php:8.2-apache

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        libpng-dev \
        libjpeg62-turbo-dev \
        libwebp-dev \
        libsqlite3-dev \
    && docker-php-ext-configure gd --with-jpeg --with-webp \
    && docker-php-ext-install -j"$(nproc)" pdo_mysql pdo_sqlite gd \
    && a2enmod headers rewrite \
    && rm -rf /var/lib/apt/lists/*

# Ensure .htaccess in uploads/ is always enforced and server signature is hidden
RUN printf 'ServerTokens Prod\nServerSignature Off\n<Directory /var/www/html>\n    AllowOverride All\n    Options -Indexes\n</Directory>\n' \
    > /etc/apache2/conf-available/hardening.conf \
    && a2enconf hardening

WORKDIR /var/www/html
COPY php-code/ /var/www/html/

RUN mkdir -p /var/www/html/uploads /var/www/html/data \
    && chown -R www-data:www-data /var/www/html/uploads /var/www/html/data \
    && chmod 755 /var/www/html/uploads /var/www/html/data

EXPOSE 80
