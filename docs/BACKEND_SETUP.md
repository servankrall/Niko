# Niko Backend — kurulum rehberi (adım adım)

> **Önce bunu oku.** Backend'e **mecbur değilsin.** Online yapay zekâyı en kolay yol
> uygulamanın içinden: **Ayarlar → Yapay Zekâ → "OpenAI‑uyumlu" → Groq → ücretsiz
> anahtarı yapıştır.** Sunucu kurmana gerek yok. Backend yalnızca "API anahtarım
> telefonda hiç durmasın, sunucuda dursun" istiyorsan gerekir. Anahtar sunucuda kalır,
> telefona hiç inmez — tek farkı budur ve kurulumu daha zordur.

Backend, OpenAI‑uyumlu bir sağlayıcıya (OpenAI, Groq, OpenRouter…) senin adına istek
atan küçük bir FastAPI servisidir. Kod `backend/` klasöründe hazır. Aşağıda **ücretsiz**
Render.com ile kurulum var; başka bir host da (Railway, Fly.io, kendi VPS'in) olur.

---

## A) Render.com ile (ücretsiz, en kolay sunucu yolu)

Gereken: bir GitHub hesabı (repo zaten sende: `servankrall/Niko`) ve bir Groq/OpenAI
API anahtarı.

1. **render.com**'a gir, GitHub ile ücretsiz kaydol.
2. Sağ üstten **New → Web Service**.
3. **Build and deploy from a Git repository** → **Next** → `servankrall/Niko` deposunu seç
   (gerekiyorsa "Connect account" ile GitHub'ı bağla).
4. Ayarları şöyle gir:
   - **Name:** `niko-backend` (ne istersen)
   - **Root Directory:** `backend`  ← **önemli** (kod bu klasörde)
   - **Runtime / Language:** `Python 3`
   - **Build Command:** `pip install -r requirements.txt`
   - **Start Command:** `uvicorn main:app --host 0.0.0.0 --port $PORT`
   - **Instance Type:** `Free`
5. **Environment Variables** (Advanced → Add Environment Variable) kısmına ekle:
   | Key | Value |
   |-----|-------|
   | `OPENAI_BASE_URL` | Groq için `https://api.groq.com/openai/v1` · OpenAI için `https://api.openai.com/v1` |
   | `OPENAI_API_KEY` | **senin gizli anahtarın** (Groq: `console.groq.com/keys`) |
   | `DEFAULT_MODEL` | Groq için `openai/gpt-oss-20b` · OpenAI için `gpt-4o-mini` |
   | `NIKO_APP_TOKEN` | (isteğe bağlı) kendi uydurduğun uzun bir parola — aşağıda açıklanıyor |
6. **Create Web Service** → bitince sana bir adres verir:
   `https://niko-backend-XXXX.onrender.com`. Bu adres senin backend'in.
7. Çalışıyor mu kontrol et: tarayıcıda `https://niko-backend-XXXX.onrender.com/health`
   aç; `{"status":"ok"}` benzeri bir cevap görmelisin.

### Uygulama tarafında
1. Niko → **Ayarlar → Yapay Zekâ → sağlayıcı: "Niko Backend"**.
2. **Backend adresi** alanına Render'ın verdiği adresi yapıştır (sonunda `/` olmasın).
3. `NIKO_APP_TOKEN` koyduysan, aynı değeri uygulamadaki **"Backend jetonu"** alanına yaz.
4. Kaydet. Artık sohbet backend üzerinden gider; anahtar telefonda durmaz.

---

## B) Docker ile (Railway, Fly.io, kendi sunucun)

`backend/Dockerfile` hazır. Herhangi bir Docker destekleyen hosta şu şekilde kurarsın:
- **Root Directory / build context:** `backend`
- Port: host `$PORT` enjekte eder; Dockerfile bunu okur (yoksa 8000).
- Aynı ortam değişkenlerini (yukarıdaki tablo) panelde gir.

Yerelde denemek istersen:
```bash
cd backend
cp .env.example .env     # .env içine anahtarını yaz (bu dosyayı ASLA commit'leme)
pip install -r requirements.txt
uvicorn main:app --reload --port 8000
# test:
curl http://localhost:8000/health
```

---

## Güvenlik ve dürüst notlar
- **`NIKO_APP_TOKEN` neden var?** Backend'in adresi internette açıktır; token koymazsan
  adresi bilen herkes senin API anahtarınla istek atıp **senin kredini harcayabilir.**
  Token koy, aynısını uygulamaya gir; backend yalnızca o jetonu göndereni kabul eder.
- **Ücretsiz plan uykuya dalar:** Render Free servis ~15 dk sessizlikte uyur; uykudan
  sonraki **ilk** cevap ~1 dk gecikebilir. Sonrası normal hızda olur.
- Gerçek anahtarını (`OPENAI_API_KEY`) yalnızca host panelindeki **Environment**
  kısmına yaz; `.env` dosyasını veya anahtarını **git'e ekleme**.
- Web araştırması (`/v1/research`) için sunucuda ayrıca `SEARCH_PROVIDER` + ilgili
  anahtarı girmen gerekir; girmezsen Niko araştırmanın kapalı olduğunu dürüstçe söyler.

Sorun olursa: Render → servis → **Logs** sekmesinde hata görünür; en sık sebep yanlış/boş
`OPENAI_API_KEY` ya da `Root Directory`'nin `backend` yapılmamış olmasıdır.
