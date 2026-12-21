--changeset auth:005-auth-password-hash

-- Пароли храним только в виде PBKDF2-записи "pbkdf2$<итерации>$<соль>$<хэш>".
-- У демо-аккаунтов из 002-seed-demo-data колонка остаётся NULL: для них
-- подходит любой пароль (демо-режим экрана входа). Новым пользователям
-- хэш проставляет POST /api/v1/auth/register.
ALTER TABLE mc.players ADD COLUMN password_hash VARCHAR(255);
