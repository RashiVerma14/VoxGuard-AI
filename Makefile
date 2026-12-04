.PHONY: up down build test backend-run frontend-run loadtest clean

up:
	docker compose up --build

down:
	docker compose down -v

build:
	cd backend && ./mvnw clean package -DskipTests
	cd frontend && npm ci && npm run build

test:
	cd backend && ./mvnw test

backend-run:
	cd backend && ./mvnw spring-boot:run

frontend-run:
	cd frontend && npm run dev

loadtest:
	k6 run loadtest/k6/voxguard-loadtest.js

clean:
	cd backend && ./mvnw clean
	rm -rf frontend/dist
