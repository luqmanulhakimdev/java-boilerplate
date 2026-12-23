.PHONY: up down build run test clean docker-build

up:
	docker compose up -d

down:
	docker compose down

build:
	./mvnw clean package -DskipTests

run:
	./mvnw spring-boot:run

test:
	./mvnw test

clean:
	./mvnw clean

docker-build:
	docker build -t java-boilerplate:latest .
