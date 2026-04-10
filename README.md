# E-Book Backend API

Spring Boot backend for the E-Library mobile app, implementing Keycloak authentication using the BFF (Backend-for-Frontend) pattern.

## Overview

This backend handles all authentication flows between the Flutter mobile app and Keycloak, providing simplified REST endpoints.

**Architecture:**
```
Flutter App ←→ Spring Boot BFF ←→ Keycloak
                  (passes          (SSO enabled
                  Keycloak         across apps)
                  tokens)
```

## Features

- Username/password authentication
- Social login (Google, Apple) via Keycloak
- Native Keycloak tokens (access + refresh)
- Token validation and refresh flow
- User profile synchronization
- SSO-ready architecture
- Reactive programming with WebFlux

## Tech Stack

- Spring Boot 4.0.5
- Spring Security 6.x
- Keycloak Admin Client 26.0.8
- PostgreSQL with R2DBC
- Java 25
