import os
import time
import uuid
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI, File, Form, Header, HTTPException, Request, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel

from db import (
    add_image,
    add_post,
    clear_timer,
    count_images,
    count_recent_images_by_ip,
    create_santa_game,
    delete_santa_game,
    count_recent_posts_by_ip,
    delete_group,
    delete_image,
    delete_post,
    get_image,
    get_post,
    get_santa_player,
    get_timer,
    init_db,
    list_group,
    list_images,
    list_posts,
    list_overrides,
    list_settings,
    list_visits,
    record_visit,
    set_overrides,
    set_setting,
    set_timer,
)

AUDIT_ADMIN_TOKEN = os.environ.get("AUDIT_ADMIN_TOKEN")
EDIT_TOKEN = os.environ.get("EDIT_TOKEN")

UPLOAD_DIR = Path(os.environ.get("UPLOAD_DIR", "uploads"))
UPLOAD_DIR.mkdir(parents=True, exist_ok=True)

CATEGORIES = {"fine-art", "design-projects", "photography"}
MAX_UPLOAD_BYTES = 15 * 1024 * 1024
MAX_IMAGES_TOTAL = 500
MAX_UPLOADS_PER_IP_HOUR = 20
MAX_CAPTION_WORDS = 100
MAX_CAPTION_CHARS = 2000
MAX_POST_WORDS = 500
MAX_POST_CHARS = 4000
MAX_POSTS_PER_IP_HOUR = 20
MAX_FILES_PER_POST = 10


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    yield


app = FastAPI(title="aarya API", lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=[
        "http://localhost:5173",
        "https://aarya.narukullapati.com",
    ],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.mount("/api/uploads", StaticFiles(directory=UPLOAD_DIR), name="uploads")


def _client_ip(request: Request, x_forwarded_for: str | None) -> str | None:
    if x_forwarded_for:
        return x_forwarded_for.split(",")[0].strip()
    return request.client.host if request.client else None


def _sniff_ext(head: bytes) -> str | None:
    if head.startswith(b"\xff\xd8\xff"):
        return ".jpg"
    if head.startswith(b"\x89PNG"):
        return ".png"
    if head[:6] in (b"GIF87a", b"GIF89a"):
        return ".gif"
    if head[:4] == b"RIFF" and head[8:12] == b"WEBP":
        return ".webp"
    if head[4:8] == b"ftyp" and head[8:12] in (b"avif", b"avis"):
        return ".avif"
    return None


def _with_url(row: dict) -> dict:
    return {**row, "url": f"/api/uploads/{row['filename']}"}


def _require_edit(x_edit_token: str | None):
    if EDIT_TOKEN and x_edit_token != EDIT_TOKEN:
        raise HTTPException(status_code=401, detail="invalid password")


@app.get("/api/health")
def health():
    return {"status": "ok"}


class TrackIn(BaseModel):
    path: str = "/"
    referrer: str | None = None


@app.post("/api/track", status_code=204)
def track(
    body: TrackIn,
    request: Request,
    user_agent: str | None = Header(None),
    accept_language: str | None = Header(None),
    x_forwarded_for: str | None = Header(None),
):
    ip = _client_ip(request, x_forwarded_for)
    record_visit(
        ip=ip,
        user_agent=user_agent,
        path=body.path[:500],
        referrer=(body.referrer or "")[:500],
        accept_language=accept_language,
    )


@app.get("/api/visits")
def visits(limit: int = 100, x_admin_token: str | None = Header(None)):
    if AUDIT_ADMIN_TOKEN and x_admin_token != AUDIT_ADMIN_TOKEN:
        raise HTTPException(status_code=401, detail="invalid admin token")
    return list_visits(min(limit, 1000))


@app.get("/api/images")
def images(category: str | None = None):
    return {"images": [_with_url(r) for r in list_images(category)]}


@app.post("/api/images", status_code=201)
async def upload_image(
    request: Request,
    files: list[UploadFile] = File(default=[]),
    file: UploadFile | None = File(None),
    caption: str = Form(""),
    category: str = Form(""),
    x_forwarded_for: str | None = Header(None),
    x_edit_token: str | None = Header(None),
):
    _require_edit(x_edit_token)
    if category not in CATEGORIES:
        raise HTTPException(status_code=400, detail="unknown category")
    caption = caption.strip()[:MAX_CAPTION_CHARS]
    if len(caption.split()) > MAX_CAPTION_WORDS:
        raise HTTPException(status_code=422, detail="caption exceeds 100 words")

    upload_files = [f for f in files] + ([file] if file else [])
    if not upload_files:
        raise HTTPException(status_code=400, detail="no files")
    if len(upload_files) > MAX_FILES_PER_POST:
        raise HTTPException(
            status_code=422, detail=f"max {MAX_FILES_PER_POST} images per post"
        )

    ip = _client_ip(request, x_forwarded_for)
    if ip and count_recent_images_by_ip(ip) + len(upload_files) > MAX_UPLOADS_PER_IP_HOUR:
        raise HTTPException(status_code=429, detail="too many uploads, try later")
    if count_images() + len(upload_files) > MAX_IMAGES_TOTAL:
        raise HTTPException(status_code=507, detail="image storage is full")

    grp = uuid.uuid4().hex
    out = []
    for f in upload_files:
        data = await f.read(MAX_UPLOAD_BYTES + 1)
        if len(data) > MAX_UPLOAD_BYTES:
            raise HTTPException(status_code=413, detail="file too large (max 15 MB)")
        ext = _sniff_ext(data[:16])
        if not ext:
            raise HTTPException(status_code=415, detail="unsupported image type")
        filename = f"{uuid.uuid4().hex}{ext}"
        (UPLOAD_DIR / filename).write_bytes(data)
        out.append(_with_url(add_image(category, caption, filename, ip, grp)))
    return {"images": out}


@app.delete("/api/images/{image_id}", status_code=204)
def remove_image(image_id: int, x_edit_token: str | None = Header(None)):
    _require_edit(x_edit_token)
    row = get_image(image_id)
    if not row:
        raise HTTPException(status_code=404, detail="image not found")
    delete_image(image_id)
    try:
        (UPLOAD_DIR / row["filename"]).unlink()
    except OSError:
        pass


@app.delete("/api/images/group/{grp}", status_code=204)
def remove_image_group(grp: str, x_edit_token: str | None = Header(None)):
    _require_edit(x_edit_token)
    rows = list_group(grp[:40])
    if not rows:
        raise HTTPException(status_code=404, detail="post not found")
    delete_group(grp[:40])
    for r in rows:
        try:
            (UPLOAD_DIR / r["filename"]).unlink()
        except OSError:
            pass


class PostIn(BaseModel):
    text: str


@app.get("/api/posts")
def posts():
    return {"posts": list_posts()}


@app.post("/api/posts", status_code=201)
def create_post(
    body: PostIn,
    request: Request,
    x_forwarded_for: str | None = Header(None),
    x_edit_token: str | None = Header(None),
):
    _require_edit(x_edit_token)
    text = body.text.strip()[:MAX_POST_CHARS]
    if not text:
        raise HTTPException(status_code=422, detail="empty post")
    if len(text.split()) > MAX_POST_WORDS:
        raise HTTPException(status_code=422, detail="post exceeds 500 words")
    ip = _client_ip(request, x_forwarded_for)
    if ip and count_recent_posts_by_ip(ip) >= MAX_POSTS_PER_IP_HOUR:
        raise HTTPException(status_code=429, detail="too many posts, try later")
    return add_post(text, ip)


@app.delete("/api/posts/{post_id}", status_code=204)
def remove_post(post_id: int, x_edit_token: str | None = Header(None)):
    _require_edit(x_edit_token)
    if not get_post(post_id):
        raise HTTPException(status_code=404, detail="post not found")
    delete_post(post_id)


class TimerIn(BaseModel):
    label: str = ""


@app.get("/api/timer")
def timer():
    row = get_timer()
    if not row:
        return {"running": False}
    return {
        "running": True,
        "label": row["label"],
        "started_at_ms": int(row["started_at_ms"]),
    }


@app.post("/api/timer", status_code=201)
def start_timer(body: TimerIn, x_edit_token: str | None = Header(None)):
    _require_edit(x_edit_token)
    set_timer(body.label.strip()[:200], int(time.time() * 1000))
    return timer()


@app.delete("/api/timer", status_code=204)
def stop_timer(x_edit_token: str | None = Header(None)):
    _require_edit(x_edit_token)
    clear_timer()


class TextOverridesIn(BaseModel):
    overrides: dict[str, str]


@app.get("/api/text")
def text_overrides():
    return {"overrides": list_overrides()}


@app.put("/api/text")
def put_text_overrides(
    body: TextOverridesIn, x_edit_token: str | None = Header(None)
):
    _require_edit(x_edit_token)
    overrides = {
        k.strip()[:500]: v[:4000]
        for k, v in body.overrides.items()
        if k.strip()
    }
    set_overrides(overrides)
    return {"overrides": overrides}


class SettingsIn(BaseModel):
    settings: dict[str, object]


@app.get("/api/settings")
def get_settings():
    import json

    out = {}
    for k, v in list_settings().items():
        try:
            out[k] = json.loads(v)
        except Exception:
            out[k] = v
    return {"settings": out}


@app.get("/api/settings/check", status_code=204)
def check_settings(x_edit_token: str | None = Header(None)):
    _require_edit(x_edit_token)


@app.put("/api/settings")
def put_settings(body: SettingsIn, x_edit_token: str | None = Header(None)):
    import json

    _require_edit(x_edit_token)
    for k, v in body.settings.items():
        if not k.strip():
            continue
        set_setting(k.strip()[:100], json.dumps(v)[:1000000])
    return {"ok": True}


class SantaPlayerIn(BaseModel):
    name: str
    recipient: str


class SantaIn(BaseModel):
    players: list[SantaPlayerIn]


@app.post("/api/santa", status_code=201)
def create_santa(
    body: SantaIn,
    request: Request,
    x_forwarded_for: str | None = Header(None),
    x_edit_token: str | None = Header(None),
):
    _require_edit(x_edit_token)
    players = [
        {"name": p.name.strip(), "recipient": p.recipient.strip()}
        for p in body.players
    ]
    players = [p for p in players if p["name"] and p["recipient"]]
    if not (3 <= len(players) <= 50):
        raise HTTPException(status_code=422, detail="need 3-50 players")
    ip = _client_ip(request, x_forwarded_for)
    return create_santa_game(players, ip)


@app.get("/api/santa/{token}")
def santa_reveal(token: str):
    row = get_santa_player(token[:64])
    if not row:
        raise HTTPException(status_code=404, detail="not found")
    return row


@app.delete("/api/santa/game/{game_id}", status_code=204)
def remove_santa_game(game_id: int, x_edit_token: str | None = Header(None)):
    _require_edit(x_edit_token)
    delete_santa_game(game_id)
