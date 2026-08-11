# GitHub Workflow Setup: Main & Dev Branch Strategy

This guide explains how to set up your new GitHub repository with a **Protected Main Branch** workflow.

## 🎯 Goal
- **`main` Branch**: Production-ready code. ONLY deployable code goes here.
- **`dev` Branch**: Staging/Integration. All new features are tested here first.
- **Rule**: No one can push directly to `main`. You must create a **Pull Request (PR)** and get **1 approval** to merge.

## 🔑 Authentication Fix (If you see "Password authentication is not supported")

GitHub no longer accepts passwords. You must use a **Personal Access Token (PAT)**.

### Quick Access: Direct Link
👉 **[Click here to generate token directly](https://github.com/settings/tokens/new)**

### Step-by-Step:
1.  Click your **Profile Picture** (top right on GitHub.com) > **Settings**
2.  Scroll down on LEFT sidebar > Click **Developer settings** (at the very bottom)
3.  Click **Personal access tokens** > **Tokens (classic)**
4.  Click **Generate new token** > **Generate new token (classic)**
5.  Give it a name (e.g., "Gullygram Mac")
6.  **Expiration**: Select "No expiration" or "90 days" (recommended)
7.  **Select Scopes**: Check ✅ **repo** (this gives full repo access)
8.  Scroll down and click **Generate token**
9.  **COPY THE TOKEN** (starts with `ghp_...`). You won't see it again!
10. When running `git push`, use this token as your **password**.

---

## � Alternative: SSH Authentication (Recommended)

Using SSH is more secure and convenient than tokens. You never need to enter credentials again.

### Option 1: Change SSH Key Comment (If Key Already Exists)

The comment in your SSH key (like `rupesh@wego.com`) is just a label. To change it:

```bash
# Edit the PUBLIC key file (.pub)
nano ~/.ssh/id_ed25519.pub
```

You'll see something like:
```
ssh-ed25519 AAAAC3Nza...bunch of characters... rupesh@wego.com
```

Simply change the email at the end to `rupeshranjan357@gmail.com`, save (Ctrl+O, Enter, Ctrl+X).

### Option 2: Generate New SSH Key (Fresh Start)

```bash
ssh-keygen -t ed25519 -C "rupeshranjan357@gmail.com"
# Press Enter to save to default location
# Enter passphrase (or leave blank)
```

### Add SSH Key to GitHub

1. Copy your public key:
   ```bash
   cat ~/.ssh/id_ed25519.pub
   ```
   
2. Go to **GitHub Settings** > **SSH and GPG keys** > **New SSH key**
   - Direct link: https://github.com/settings/ssh/new
   
3. Paste the entire key (starts with `ssh-ed25519`)

4. Click **Add SSH key**

### Switch Repository to SSH

If you started with HTTPS (`https://github.com/...`), switch to SSH:

```bash
git remote set-url origin git@github.com:gullygram/gullygram.git
```

Verify:
```bash
git remote -v
```

Now you can push without entering credentials:
```bash
git push -u origin main
```

---

## �🛠️ Step 1: Push Local Code to GitHub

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

## � Adding Team Members (Collaborators)

To give your friends/developers access to your private repository:

### Direct Link
👉 **https://github.com/gullygram/gullygram/settings/access**

### Step-by-Step:
1. Go to your repository: **https://github.com/gullygram/gullygram**
2. Click **Settings** tab
3. Click **Collaborators** (left sidebar)
4. Click **Add people**
5. Enter their **GitHub username** or **email**
6. Select permission level:
   - **Read**: Can view and clone only
   - **Write**: Can push to branches (recommended for developers)
   - **Admin**: Full control (only for trusted leads)
7. Click **Add [username] to this repository**

They'll receive an email invitation. Once accepted, they can clone and push to the repo.

### Recommended Permission Setup
- **Developers**: **Write** access
- **Project Lead**: **Admin** access
- **Reviewers/QA**: **Read** access (can comment on PRs)

---

## 🖥️ Windows Troubleshooting (Permission Denied)

If your friend sees `Permission denied (publickey)` on Windows, SSH is likely not setup correctly.

**Easiest Fix: Use HTTPS instead of SSH**

Run this command instead:
```bash
git clone https://github.com/gullygram/gullygram.git
```

When asked for authentication:
1. **Username**: Their GitHub username
2. **Password**: Their **Personal Access Token** (NOT their login password)

---

## �🛡️ Step 2: Configure Branch Protection Rules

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
