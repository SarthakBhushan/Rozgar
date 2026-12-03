# 🚀 Rozgar Backend (KaroBiz)

<div align="center">

![Java](https://img.shields.io/badge/Java-21-orange?style=for-the-badge&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.0.6-6DB33F?style=for-the-badge&logo=springboot)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Database-336791?style=for-the-badge&logo=postgresql)
![JWT](https://img.shields.io/badge/Security-JWT-blue?style=for-the-badge)
![Redis](https://img.shields.io/badge/Redis-Cache-red?style=for-the-badge&logo=redis)
![WebSocket](https://img.shields.io/badge/WebSocket-Real--Time-green?style=for-the-badge)

**Backend service powering KaroBiz (Rozgar) — a B2B marketplace connecting buyers and verified suppliers across India.**

</div>

---

# 📖 Overview

Rozgar Backend is a Spring Boot REST API that enables B2B marketplace transactions: email OTP signup, business profile management, product catalogs, RFQ postings, quote submissions, real-time STOMP negotiation chat, Razorpay payments, and automated invoice generation.

---

# ✨ Features

### 👤 Authentication & Authorization
- Email OTP registration via Brevo
- Password authentication with BCrypt hashing
- JWT Bearer Token authorization
- Role-based authorization (`CUSTOMER`, `ADMIN`)

### 🏢 Business Management
- Business registration & profile management
- Blank/optional GST & PAN handling with uniqueness guarantees
- Bank details storage for seller payouts
- Admin verification workflow (`PENDING` → `VERIFIED`)

### 📦 Catalog Management
- Product catalog listings and categories
- Image uploads powered by MinIO / S3 compatible storage
- Unified browsing feed with category and item type filtering

### 📄 RFQ (Request For Quotation)
- Buyer RFQ creation & deadline management
- Quotation submission by sellers
- Quote acceptance flow with auto-order creation

### 💬 Real-Time Chat
- STOMP/SockJS WebSocket channel secured with participant Interceptors
- Buyer ↔ Seller negotiation thread for accepted quotes
- Persistent message history and unread tracking

### 💳 Payment & Invoicing
- Razorpay order creation and signature verification
- Automatic 18% GST calculation on orders
- Seller platform fee payout routing
- Automated PDF/JSON invoice generation upon payment completion

---

# 🛠 Tech Stack

| Category | Technology |
|-----------|------------|
| Language | Java 21 |
| Framework | Spring Boot 4.0.6 |
| Security | Spring Security 6, JWT |
| Database | PostgreSQL |
| Migrations | Flyway |
| Cache & Storage | Redis, MinIO / AWS S3 |
| Email Service | Brevo API |
| Payment | Razorpay |
| Real-Time | WebSocket (STOMP + SockJS) |
| Rate Limiting | Bucket4j |
| Build Tool | Maven |

---

# 🚀 Getting Started

## Requirements
- Java 21+
- Maven 3.8+
- PostgreSQL
- Redis

## Environment Variables
```properties
LOCAL_DB_URL=jdbc:postgresql://localhost:5432/rozgar
LOCAL_DB_USERNAME=postgres
LOCAL_DB_PASSWORD=postgres
JWT_SECRET=your_jwt_secret_key
BREVO_API_KEY=your_brevo_key
RAZORPAY_KEY_ID=your_razorpay_key
RAZORPAY_KEY_SECRET=your_razorpay_secret
```

## Build & Run
```bash
./mvnw clean package -DskipTests
java -jar target/rozgar-backend-0.0.1-SNAPSHOT.jar
```
Server starts at `http://localhost:8080`.

---

# 📄 License
MIT License.
