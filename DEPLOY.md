# Deploying Campusly on Railway

Campusly is a Java server, so it runs on Railway (not Vercel). The `Dockerfile` in this folder does everything:
it compiles the Java code, serves the website and keeps all txt data in a volume.

## 1. Create the service
1. Push this folder to GitHub (never `config.txt`: it is in `.gitignore`).
2. Go to railway.com, log in with GitHub, then **New Project → Deploy from GitHub repo** → pick the Campusly repo.
   Railway finds the `Dockerfile` and builds it.

## 2. Add a volume (keeps the data)
Without a volume, every restart or redeploy wipes new accounts, posts and saved API keys.
- Right-click the service (or **+ New → Volume**) → attach it to the service.
- **Mount path:** `/app/storage`

On the first start the demo data from GitHub is copied into the volume. After that the volume is used.

## 3. Variables (service → Variables)

| Variable | Needed? | Value |
|---|---|---|
| `API_KEY` | Recommended | Your ILMU key (starts with `sk-`). Shared key used when a user has not saved their own. Without it, AI features use the Java fallback. |
| `ADMIN_PASSWORD` | **Yes** | A new admin password. The demo one (`admin123`) is public on GitHub. |
| `AI_MODEL` | Optional | Default `ilmu-mini-v3.3`. Use `ilmu-glm-5.3-flash` if your ILMU plan only covers coding models. |
| `AI_PROVIDER` | Optional | Default `ilmu`. Other values: `openai`, `claude`, `gemini`. |
| `AI_DAILY_LIMIT` | Optional | AI requests per user per day. `0` = no limit. |

Do **not** set `PORT`: Railway sets it. `HOST=0.0.0.0` and `DEMO_ADMIN=0` are already in the Dockerfile.

Users can still enter their own ILMU key on the website; it is saved in `config.txt` inside the volume.

## 4. Get the link
Service → **Settings → Networking → Generate Domain**. Open the `https://....up.railway.app` link.

## Notes
- Sign-up codes are not emailed: the code is shown on the screen (simulated email, as in the report).
- The demo student accounts (`pass123`) stay so the judges can log in.
- Running on your own computer is unchanged: `run.bat`, `config.txt`, http://localhost:8080.
