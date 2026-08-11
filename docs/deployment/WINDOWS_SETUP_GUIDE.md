# 🪟 Windows Setup Guide for GullyGram

This guide will help you set up the GullyGram project on your Windows machine.

---

## 🛠️ Prerequisites (Install these first)

### 1. Node.js (for Frontend)
*   **Download**: [Node.js LTS Version](https://nodejs.org/)
*   **Verify**: Open Command Prompt (cmd) and run: `node -v`

### 2. Java 17+ (for Backend)
*   **Download**: [OpenJDK 17](https://adoptium.net/) (Select Windows/x64/JDK)
*   **Verify**: Run `java -version`

### 3. PostgreSQL (Database)
*   **Option A (Easier): Docker Desktop**
    *   Download [Docker Desktop for Windows](https://www.docker.com/products/docker-desktop/)
    *   Run `docker -v`
*   **Option B: Manual Install**
    *   Download [PostgreSQL Installer](https://www.postgresql.org/download/windows/)
    *   Remember your **password** (default usually `postgres`)

### 4. Git (Version Control)
*   **Download**: [Git for Windows](https://git-scm.com/download/win)
*   **Verify**: Run `git --version`

---

## 🚀 Step 1: Clone the Repository

Open **Command Prompt** or **Git Bash** in your desired folder:

```bash
git clone https://github.com/gullygram/gullygram.git
cd gullygram
```

---

## 🐘 Step 2: Setup Database (PostgreSQL)

### If using Docker (Recommended)
Run this command in the project root:
```bash
docker-compose up -d
```

### If using Manual PostgreSQL
1.  Open **pgAdmin** or SQL Shell.
2.  Create a database named `gullygram`.
3.  Update `src/main/resources/application.properties` (or yaml) if your password is not `postgres`.

---

## ☕ Step 3: Run Backend (Spring Boot)

Open a terminal in the root `gullygram` folder:

**Using Command Prompt:**
```cmd
mvnw.cmd spring-boot:run
```

**Using Git Bash / PowerShell:**
```bash
./mvnw spring-boot:run
```

✅ **Success**: You should see `Started GullygramApplication in ... seconds`.
Backend runs at: [http://localhost:8080](http://localhost:8080)

---

## ⚛️ Step 4: Run Frontend (React)

Open a **new** terminal window, navigate to the frontend folder:

```bash
cd frontend
npm install
npm run dev
```

✅ **Success**: You should see `Local: http://localhost:5173/` (or 3000).
Open that link in Chrome/Edge.

---

## 🐛 Troubleshooting

*   **'mvnw' is not recognized**: Ensure you are in the root folder. Try using `.\mvnw.cmd` in PowerShell.
*   **Database connection refused**: Check if Docker is running or if your local PostgreSQL service is started.
*   **'npm' not found**: Restart your terminal after installing Node.js.
