# VINJava — простой запуск с PostgreSQL

1. Откройте папку VINJava в IntelliJ IDEA как Maven-проект (pom.xml). JDK 21.
2. Дождитесь загрузки зависимости org.postgresql:postgresql:42.7.5 (Reload All Maven Projects при необходимости).
3. В Run → Edit Configurations создайте Application: Main class vinsearch.Main, module VINJava (или имя импортированного Maven-модуля).
4. В Environment variables добавьте VIN_DB_PASSWORD с паролем PostgreSQL. По умолчанию URL jdbc:postgresql://localhost:5432/vinsearch, пользователь postgres; если отличаются, добавьте VIN_DB_URL и VIN_DB_USER. Не публикуйте пароль.
5. Запустите Main.java, введите ID уже существующего запроса, например R-001. Enter без ID выбирает R-001.

Пример на неизменённых демонстрационных данных seed.sql: R-001 — предложения O-002 (1100) и O-001 (1250); R-004 — O-004 (2450, проверенный аналог); R-002 — запрос уточнения. Фактический результат зависит от данных вашей БД.

Также поддерживаются аргументы --request R-001 --ranking delivery (или price). Проверка регрессии из корня проекта: mvn compile; java -cp target/classes vinsearch.TestRunner; java -cp target/classes vinsearch.DomainTestRunner. В БД: SELECT * FROM selection WHERE request_id='R-001';
