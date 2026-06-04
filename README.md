# DonorConnect — Full Stack Blood Bank Management System

> A scalable **full-stack blood bank management system** built using **React, Spring Boot Microservices, Apache Kafka, Eureka, and MySQL** for donor management, blood inventory tracking, transfusion workflows, notifications, and hospital operations.

✅ Project Status: Completed

---

## Overview

DonorConnect is a microservices-based blood bank management platform designed to streamline the complete blood donation and transfusion lifecycle.

The system manages:

* Donor registration and eligibility
* Blood donation and screening
* Blood component inventory management
* Transfusion and issue workflows
* Safety monitoring and adverse reaction tracking
* Notifications and reporting
* Role-based dashboards for staff and donors

The platform follows a **modern microservices architecture** with asynchronous communication using **Apache Kafka** and service discovery using **Eureka Server**.

---

## Tech Stack

### Frontend

* React JS (Vite)
* JavaScript
* HTML5
* Bootstrap 5
* React Router
* Axios
* JWT Authentication

### Backend

* Java 17
* Spring Boot 3
* Spring Cloud
* Spring Cloud Gateway
* Eureka Server
* OpenFeign
* Apache Kafka
* REST APIs

### Database

* MySQL 8

### DevOps & Tools

* Docker Compose
* Maven
* IntelliJ IDEA
* VS Code
* Git & GitHub

---

## System Architecture

The backend follows a **microservices architecture** where services communicate through:

* **REST APIs** (Synchronous communication)
* **Apache Kafka** (Event-driven communication)
* **Eureka Service Discovery**
* **Spring Cloud API Gateway**

### Core Services

| Service                | Purpose                                     |
| ---------------------- | ------------------------------------------- |
| Authentication Service | User login, roles, audit logs               |
| Donor Service          | Donor registration, appointments, screening |
| Blood Supply Service   | Donations, components, inventory            |
| Transfusion Service    | Crossmatch and blood issue                  |
| Safety Service         | Reactions and lookback tracing              |
| Billing Service        | Billing generation                          |
| Reporting Service      | Automated reports                           |
| Notification Service   | Alerts and notifications                    |
| Config Service         | System configuration                        |

---

## Project Structure

```text
DonorConnect/
│── frontend/              # React frontend
│── backend/               # Spring Boot microservices
│── README.md
```

### Detailed Documentation

Each module has its own detailed setup guide:

* Frontend setup → `frontend/README.md`
* Backend setup → `backend/README.md`

---

## Features

### Public Website

* Blood donation awareness
* Government policies
* Educational content
* Public information pages

### Staff Dashboard

* Role-based access control
* Donor registration
* Appointment management
* Blood donation tracking
* Screening management
* Inventory monitoring
* Blood issue workflows
* Safety & reaction tracking

### Donor Portal

* Personal dashboard
* Donation history
* Profile management
* Notifications

### Backend Features

* Microservices architecture
* Kafka event-driven workflows
* Eureka service discovery
* API Gateway routing
* Scheduler jobs
* JWT authentication
* Role-based authorization

---

## Architecture Highlights

### Event-Driven Communication (Kafka)

The system uses Kafka for asynchronous processing.

Example workflows:

* Reactive blood test → quarantine + notifications + safety trace
* Blood component issued → inventory update + billing generation
* Donor flagged → automatic notification

---

## Getting Started

### Prerequisites

Make sure the following are installed:

* Java 17+
* Node.js 18+
* MySQL 8+
* Apache Kafka
* Maven
* Git

### Frontend Setup

Detailed instructions are available in:

```text
frontend/README.md
```

### Backend Setup

Detailed instructions are available in:

```text
backend/README.md
```

---

## Future Enhancements

* Real-time analytics dashboard
* Email and SMS notifications
* Advanced reporting and visualization
* AI-based blood demand prediction
* Cloud deployment support
* Enhanced monitoring & observability

---

## Project Status

✅ **Completed**

DonorConnect is a fully developed full-stack blood bank management platform built using a modern microservices architecture. The system includes role-based dashboards, donor and inventory management, transfusion workflows, Kafka-driven asynchronous processing, reporting, notifications, and secure API communication through Spring Cloud Gateway.


---

## Contributors

Developed as a **full-stack microservices project** using modern enterprise technologies.
