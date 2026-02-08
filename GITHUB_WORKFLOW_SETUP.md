# GitHub Workflow Setup: Main & Dev Branch Strategy

This guide explains how to set up your new GitHub repository with a **Protected Main Branch** workflow.

## 🎯 Goal
- **`main` Branch**: Production-ready code. ONLY deployable code goes here.
- **`dev` Branch**: Staging/Integration. All new features are tested here first.
- **Rule**: No one can push directly to `main`. You must create a **Pull Request (PR)** and get **1 approval** to merge.

---

## 🛠️ Step 1: Push Local Code to GitHub

First, link your local folder to your new GitHub repository and set up the branches.

### 1.1 Initialize & Link Remote
Run these commands in your project root (`/Users/rupeshsingh/Gullygram`):

```bash
# Initialize git if not already done
git init

# OPTIONAL: if you see "error: remote origin already exists."
# Run this to remove the old link first:
git remote remove origin

# Add your new GitHub repo URL (Replace URL with your actual new repo link)
git remote add origin https://github.com/YOUR_USERNAME/NEW_REPO_NAME.git

# Verify remote
git remote -v
```

### 1.2 Create & Push `main` (Production)
```bash
# OPTIONAL: Set your git identity for THIS repo if different from global
git config user.name "Your Name"
git config user.email "your.new.email@example.com"

# Ensure you are on main
# If main already exists, just switch to it:
git checkout main
# If main does NOT exist, create it:
# git checkout -b main

# Add all files
git add .

# Commit
git commit -m "Initial commit of GullyGram"

# Push to validated main branch
git push -u origin main
```

### 1.3 Create & Push `dev` (Development)
```bash
# Create dev branch from main
git checkout -b dev

# Push dev to GitHub
git push -u origin dev
```

✅ **Result**: You now have two identical branches on GitHub: `main` and `dev`.

---

## 🛡️ Step 2: Configure Branch Protection Rules

This is the most important step to enforce the "1 Approval" rule.

1.  Go to your Repository on **GitHub.com**.
2.  Click **Settings** (top right tab).
3.  On the left sidebar, click **Branches**.
4.  Click **Add branch protection rule**.

### Rule 1: Protect `main` (Production)
*   **Branch name pattern**: `main`
*   **Check the following boxes**:
    *   [x] **Require a pull request before merging**
    *   [x] **Require approvals**
        *   set **Required number of approvals** to **1**
    *   [x] **Dismiss stale pull request approvals when new commits are pushed** (Optional but recommended)
    *   [x] **Do not allow bypassing the above settings** (Optional: check this if you want to force YOURSELF to use PRs too)
*   Click **Create** / **Save changes**.

### Rule 2: Protect `dev` (Optional but Recommended)
*   **Branch name pattern**: `dev`
*   **Check the following boxes**:
    *   [x] **Require a pull request before merging**
    *   [x] **Require approvals** (Set to 1)
*   Click **Create** / **Save changes**.

---

## 🔄 Step 3: Daily Development Workflow

Here is how you and your team should work to follow this rule.

### 🧑‍💻 The Developer Flow

1.  **Start a new feature**
    Always start from `dev`, not `main`.
    ```bash
    git checkout dev
    git pull origin dev            # Get latest changes
    git checkout -b feature/camera-setup  # Create feature branch
    ```

2.  **Code & Commit**
    ```bash
    git add .
    git commit -m "Added native camera support"
    ```

3.  **Push Feature**
    ```bash
    git push origin feature/camera-setup
    ```

4.  **Create Pull Request (PR)**
    *   Go to GitHub.
    *   Create PR: **`feature/camera-setup`** ➡️ **`dev`**
    *   **Ask a team member to review.**

5.  **Merge to `dev`**
    *   Once approved, merge into `dev`.
    *   **Deploy `dev`** to a staging environment (or test the APK locally).

### 🚀 The Release Flow (Going to Production)

When `dev` is stable and tested, move it to `main`.

1.  **Create Pull Request (PR)**
    Replace with your actual deployment workflow.

---

## 🔑 Key Commands Cheat Sheet

| Action | Command |
| :--- | :--- |
| **Check Branch** | `git branch` |
| **Switch to Dev** | `git checkout dev` |
| **Get Latest** | `git pull origin dev` |
| **New Feature** | `git checkout -b feature/my-feature` |
| **Push Feature** | `git push origin feature/my-feature` |

---
