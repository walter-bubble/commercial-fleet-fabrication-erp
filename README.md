# 🚛 Commercial Fleet Fabrication & Workshop ERP

### Enterprise Resource Planning for Commercial Truck Body Building, Repairs, Workshop Operations & Financial Management

![Java](https://img.shields.io/badge/Java-25-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-brightgreen?logo=springboot)
![React](https://img.shields.io/badge/React-Vite-blue?logo=react)
![PostgreSQL](https://img.shields.io/badge/Database-PostgreSQL-316192?logo=postgresql)
![Security](https://img.shields.io/badge/Security-Spring%20Security-green)
![API](https://img.shields.io/badge/API-REST-blue)

---

## 📌 Overview

**Commercial Fleet Fabrication & Workshop ERP** is a full-stack enterprise management platform designed to digitize and streamline the operations of commercial truck body-building, vehicle repair, and heavy-vehicle engineering workshops.

The system replaces fragmented paper-based job cards, manual inventory records, physical material requisitions, and disconnected financial spreadsheets with a centralized, role-based digital platform.

It integrates customer management, quotation generation, vehicle fabrication tracking, inventory management, procurement, payment processing, payroll, and financial analytics into one connected workflow.

The platform is designed around real-world workshop operations, with financial approval controls, automated payment reconciliation, and job-level profitability monitoring.

## ✨ Core Features

### 🔐 Authentication & Access Management
- JWT-based authentication and authorization.
- Six specialized user roles with role-based access control.
- Public customer registration.
- Controlled internal staff registration through administrator-issued invitations.
- Single-use, email-locked invitation tokens.
- Invitation expiration after 48 hours.
- Protected administrative endpoints.

### 🚚 Customer Orders & Quotation Management
- Custom commercial truck body-building requests.
- Structural and mechanical repair requests.
- Ready-made truck body ordering.
- Chassis model and axle configuration selection.
- Support for 4x2, 6x2, 6x4, and 8x4 configurations.
- Body and cabin color specifications.
- Optional vehicle accessories and add-ons.
- Itemized quotation generation.
- Configurable staged payment milestones, such as 50%, 30%, and 20%.

### 🏭 Workshop & Fabrication Management
- Seven-stage vehicle fabrication workflow.
- Vehicle-specific production tracking.
- Workshop progress photograph uploads.
- Deposit-gated fabrication authorization.
- Job-based material consumption tracking.
- Workshop artisan and support staff registration.
- Final vehicle release restricted until full payment clearance.

### 💳 Payment & Financial Management
- Safaricom M-Pesa Daraja API integration.
- M-Pesa STK Push payment initiation.
- Automated payment confirmation through Daraja callbacks.
- Staged customer payment processing.
- Bank EFT/RTGS payment slip uploads.
- Accountant-managed bank payment verification.
- Dynamic PDF proforma invoice generation using OpenPDF.
- M-Pesa B2C supplier and payroll disbursements.

### 📦 Inventory & Procurement Management
- Centralized raw material inventory.
- Material issuance against individual vehicle job numbers.
- Automatic recording of material costs.
- Low-stock monitoring and alerts.
- Procurement requisition management.
- Supplier budget preparation.
- Super administrator budget approval.
- Supplier payment disbursement.
- Stock delivery confirmation and inventory updates.

### 👷 Employee & Payroll Management
- Workshop employee and artisan registration.
- Employee verification by the workshop foreman.
- Payroll enrollment by the accountant.
- Employee pay-rate configuration.
- Payroll batch preparation.
- Administrative payroll approval.
- M-Pesa B2C salary disbursements.

### 📊 Financial Analytics & Profitability
- Vehicle-level revenue and expense tracking.
- Automatic aggregation of material costs and direct job expenses.
- Gross profit calculations.
- Gross profit margin percentages.
- Low-margin alerts.
- Workshop-wide revenue and expense summaries.
- Payroll and procurement expense tracking.
- Net profit reporting.

---

## 👥 User Roles & Permissions

The platform implements role-based access control to separate operational responsibilities and maintain financial accountability.

| Role | Responsibilities |
|---|---|
| `SUPER_ADMIN` | System administration, staff invitations, procurement approvals, payroll approvals, and financial oversight. |
| `CLIENT` | Customer registration, order submission, quotation review, payments, and order tracking. |
| `SALES_ADMIN` | Customer order management, quotations, pricing, and product catalog management. |
| `WORKSHOP_FOREMAN` | Fabrication tracking, workshop employee registration, and production supervision. |
| `PROCUREMENT_STORES` | Inventory management, material issuance, procurement requisitions, and stock receiving. |
| `ACCOUNTANT` | Payment verification, financial management, payroll preparation, supplier budgets, and approved disbursements. |

---

## 🔄 System Workflow

The application connects the entire operational lifecycle of a commercial vehicle fabrication business.

1. **Customer Registration:** Customers create accounts and submit custom body-building, repair, or ready-made body requests.
2. **Quotation Generation:** The sales department reviews specifications, prepares itemized quotations, and configures payment milestones.
3. **Deposit Payment:** Customers pay the required initial deposit through M-Pesa or an approved bank transfer.
4. **Workshop Production:** Once the deposit is confirmed, the workshop foreman manages fabrication through seven production milestones.
5. **Inventory & Procurement:** Materials are issued against vehicle jobs, while low-stock items trigger procurement requisitions.
6. **Financial Approval:** The accountant prepares supplier budgets and payroll batches for super administrator approval.
7. **Final Vehicle Release:** The system restricts vehicle release until the customer's outstanding balance is fully cleared.
8. **Financial Analysis:** Revenue and operational expenses are aggregated to calculate job-level and workshop-wide profitability.

---

## 🛠️ Technology Stack

| Layer | Technologies |
|---|---|
| Backend Language | Java 25 |
| Backend Framework | Spring Boot 4.2 |
| Persistence | Spring Data JPA |
| Security | Spring Security, JWT |
| Database | PostgreSQL |
| Payment Integration | Safaricom M-Pesa Daraja API |
| Payment Processing | STK Push, B2C, Webhooks |
| Cloud Storage | Cloudinary |
| PDF Generation | OpenPDF |
| Frontend | React |
| Frontend Tooling | Vite |
| Styling | Tailwind CSS |
| HTTP Client | Axios |
| Build Tool | Maven |

---

## 🏗️ System Modules & REST API

The backend exposes RESTful endpoints organized around the application's major business modules.

### 1. Authentication & Staff Invitations

**Base URL:** `/api/auth`

| Method | Endpoint | Access |
|---|---|---|
| POST | `/register` | Public |
| POST | `/login` | Public |
| POST | `/invites` | SUPER_ADMIN |
| GET | `/invites` | SUPER_ADMIN |

### 2. Employee Management

**Base URL:** `/api/employees`

| Method | Endpoint | Access |
|---|---|---|
| POST | `/` | WORKSHOP_FOREMAN |
| GET | `/pending-payroll` | ACCOUNTANT, SUPER_ADMIN |
| PATCH | `/{employeeId}/enroll-payroll` | ACCOUNTANT |

### 3. Catalog Management

**Base URL:** `/api/catalog`

| Method | Endpoint | Access |
|---|---|---|
| GET | `/chassis-models` | Public |
| POST | `/chassis-models` | SALES_ADMIN, SUPER_ADMIN |
| GET | `/body-types` | Public |
| POST | `/body-types` | SALES_ADMIN, SUPER_ADMIN |
| GET | `/ready-made-bodies` | Public |
| POST | `/ready-made-bodies` | SALES_ADMIN, SUPER_ADMIN |
| GET | `/addons` | Public |

### 4. Orders & Fabrication

**Base URL:** `/api/orders`

| Method | Endpoint | Access |
|---|---|---|
| POST | `/` | CLIENT |
| GET | `/my-orders` | CLIENT |
| GET | `/` | Staff Roles |
| POST | `/{orderId}/quote` | SALES_ADMIN, SUPER_ADMIN |
| POST | `/{orderId}/stages` | WORKSHOP_FOREMAN |
| GET | `/{orderId}/proforma-pdf` | Authenticated Users |

### 5. Repairs & Payments

**Base URLs:** `/api/repairs`, `/api/payments`

| Method | Endpoint | Access |
|---|---|---|
| POST | `/api/repairs` | CLIENT |
| POST | `/api/payments/mpesa/stk-push` | CLIENT |
| POST | `/api/payments/{milestoneId}/eft-slip` | CLIENT |
| PATCH | `/api/payments/{milestoneId}/verify-eft` | ACCOUNTANT |

### 6. Inventory & Procurement

**Base URL:** `/api/procurement`

| Method | Endpoint | Access |
|---|---|---|
| GET | `/inventory/low-stock` | PROCUREMENT_STORES, ACCOUNTANT, SUPER_ADMIN |
| POST | `/inventory/issue` | PROCUREMENT_STORES |
| POST | `/requisitions` | PROCUREMENT_STORES |
| PUT | `/requisitions/{id}/budget` | ACCOUNTANT |
| PATCH | `/requisitions/{id}/approve` | SUPER_ADMIN |
| POST | `/requisitions/{id}/disburse` | ACCOUNTANT |
| PATCH | `/requisitions/{id}/receive-stock` | PROCUREMENT_STORES |

### 7. Finance & Payroll

**Base URL:** `/api/finance`

| Method | Endpoint | Access |
|---|---|---|
| POST | `/payroll/batches` | ACCOUNTANT |
| PATCH | `/payroll/batches/{batchId}/approve` | SUPER_ADMIN |
| POST | `/payroll/batches/{batchId}/disburse` | ACCOUNTANT |
| GET | `/analytics/orders/{orderId}/margin` | SUPER_ADMIN |
| GET | `/analytics/summary` | SUPER_ADMIN |

---

## 🔒 Financial Governance & Security

A major architectural consideration is the separation of financial responsibilities through a maker-checker-approver workflow.

The system enforces the following controls:

- **Role-Based Authorization:** Users can only access operations permitted by their assigned roles.
- **Controlled Staff Onboarding:** Internal accounts require administrator-issued invitation tokens.
- **Payment Verification:** M-Pesa payments are confirmed through callbacks, while bank transfers require accountant verification.
- **Procurement Approval:** Supplier budgets must receive super administrator approval before disbursement.
- **Payroll Approval:** Payroll batches must be approved before salary disbursement.
- **Production Authorization:** Fabrication cannot commence before the required deposit is confirmed.
- **Vehicle Release Control:** Final vehicle release is restricted until full payment clearance.

These controls promote accountability, reduce unauthorized financial transactions, and maintain clear separation of duties.

---

## ⚙️ Environment Configuration

The application requires environment variables for database connectivity, authentication, payment processing, and cloud storage.

| Variable | Description |
|---|---|
| `DB_URL` | PostgreSQL JDBC connection URL |
| `DB_USERNAME` | PostgreSQL username |
| `DB_PASSWORD` | PostgreSQL password |
| `JWT_SECRET` | Base64-encoded 512-bit JWT signing secret |
| `BOOTSTRAP_ADMIN_CODE` | Initial SUPER_ADMIN registration code |
| `MPESA_ENV` | Daraja environment (`sandbox` or `production`) |
| `MPESA_CONSUMER_KEY` | Daraja consumer key |
| `MPESA_CONSUMER_SECRET` | Daraja consumer secret |
| `MPESA_SHORTCODE` | M-Pesa Paybill or Till shortcode |
| `MPESA_PASSKEY` | Lipa Na M-Pesa Online passkey |
| `MPESA_WEBHOOK_SECRET` | Payment callback validation secret |
| `MPESA_CALLBACK_BASE_URL` | Public HTTPS callback URL |
| `CLOUDINARY_CLOUD_NAME` | Cloudinary cloud name |
| `CLOUDINARY_API_KEY` | Cloudinary API key |
| `CLOUDINARY_API_SECRET` | Cloudinary API secret |
| `CORS_ORIGINS` | Allowed frontend origins |

### Example Configuration

Create a local environment configuration using the variables above.

```properties
DB_URL=jdbc:postgresql://localhost:5432/workshop_erp
DB_USERNAME=postgres
DB_PASSWORD=your_password

JWT_SECRET=your_base64_secret
BOOTSTRAP_ADMIN_CODE=your_admin_code

MPESA_ENV=sandbox
MPESA_CONSUMER_KEY=your_consumer_key
MPESA_CONSUMER_SECRET=your_consumer_secret
MPESA_SHORTCODE=your_shortcode
MPESA_PASSKEY=your_passkey
MPESA_WEBHOOK_SECRET=your_webhook_secret
MPESA_CALLBACK_BASE_URL=https://your-domain.com

CLOUDINARY_CLOUD_NAME=your_cloud_name
CLOUDINARY_API_KEY=your_api_key
CLOUDINARY_API_SECRET=your_api_secret

CORS_ORIGINS=http://localhost:5173
```

> **Security:** Never commit actual credentials, API keys, passwords, or production secrets to GitHub. Use environment variables or a dedicated secrets manager.

---

## 💡 Key Engineering Concepts Demonstrated

- Enterprise application architecture.
- RESTful API development.
- Java and Spring Boot backend engineering.
- Spring Security and JWT authentication.
- Role-based access control.
- Relational database design and persistence.
- Third-party API integration.
- Event-driven payment confirmation.
- Cloud-based file and image management.
- Dynamic PDF generation.
- Multi-stage business workflow automation.
- Financial approval and disbursement controls.
- Inventory and procurement management.
- Payroll processing.
- Business intelligence and profitability analytics.

---

## 🎯 Project Objective

The objective of this project is to demonstrate how modern software engineering can transform complex industrial operations into an integrated digital management system.

By connecting customer management, workshop production, procurement, inventory, payment processing, payroll, and financial analytics, the platform provides a unified approach to managing commercial vehicle fabrication and repair operations.

---

## 👨‍💻 Author

**Walter Munene**

Software Developer | Java Backend Developer

- GitHub: [@walter-bubble](https://github.com/walter-bubble)

---

*Built with Java, Spring Boot, PostgreSQL, React, and modern enterprise application development practices.*
