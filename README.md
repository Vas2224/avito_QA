# Avito QA — Автоматические API-тесты

## Установка

Склонируйте репозиторий:

```bash
git clone <url-репозитория>
cd Avito_QA
```

Убедитесь, что установлены **Java 17** и **Maven**:

```bash
java -version
mvn -version
```

Если Java не установлена — скачайте JDK 17 с [официального сайта Oracle](https://www.oracle.com/java/technologies/downloads/#java17) и установите.

Если Maven не установлен — скачайте с [maven.apache.org](https://maven.apache.org/download.cgi) и добавьте в `PATH`.

## Запуск тестов

Все тесты:

```bash
mvn clean test
```

Один класс:

```bash
mvn test -Dtest=CreateItemTest
```

Один метод:

```bash
mvn test -Dtest=CreateItemTest#tk01_createItemWithValidData
```

## Результаты

Отчёты после запуска находятся в `target/surefire-reports/`.

Часть тестов падает намеренно — они фиксируют баги API. Сообщение об ошибке содержит баг-репорт с описанием проблемы.
