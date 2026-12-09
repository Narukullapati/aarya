import os
import uuid

import pymysql
import pymysql.cursors

SCHEMA = """
CREATE TABLE IF NOT EXISTS visits (
    id INT AUTO_INCREMENT PRIMARY KEY,
    ts TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    ip VARCHAR(45),
    user_agent TEXT,
    path VARCHAR(500),
    referrer VARCHAR(500),
    accept_language VARCHAR(255),
    INDEX idx_visits_ts (ts)
)
"""

POSTS_SCHEMA = """
CREATE TABLE IF NOT EXISTS posts (
    id INT AUTO_INCREMENT PRIMARY KEY,
    ts TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    body TEXT,
    ip VARCHAR(45),
    INDEX idx_posts_ts (ts)
)
"""

IMAGES_SCHEMA = """
CREATE TABLE IF NOT EXISTS images (
    id INT AUTO_INCREMENT PRIMARY KEY,
    ts TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    category VARCHAR(50) NOT NULL,
    caption TEXT,
    filename VARCHAR(255) NOT NULL,
    grp VARCHAR(40),
    ip VARCHAR(45),
    INDEX idx_images_category (category),
    INDEX idx_images_grp (grp),
    INDEX idx_images_ts (ts)
)
"""

TIMER_SCHEMA = """
CREATE TABLE IF NOT EXISTS timer (
    id TINYINT PRIMARY KEY,
    label VARCHAR(200) NOT NULL DEFAULT '',
    started_at_ms BIGINT NOT NULL
)
"""

SANTA_SCHEMA = """
CREATE TABLE IF NOT EXISTS santa_games (
    id INT AUTO_INCREMENT PRIMARY KEY,
    ts TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    ip VARCHAR(45)
)
"""

SANTA_PLAYERS_SCHEMA = """
CREATE TABLE IF NOT EXISTS santa_players (
    id INT AUTO_INCREMENT PRIMARY KEY,
    game_id INT NOT NULL,
    name VARCHAR(200),
    token VARCHAR(64) NOT NULL UNIQUE,
    recipient VARCHAR(200),
    INDEX idx_sp_game (game_id)
)
"""


SETTINGS_SCHEMA = """
CREATE TABLE IF NOT EXISTS site_settings (
    k VARCHAR(100) PRIMARY KEY,
    v MEDIUMTEXT
)
"""


TEXT_OVERRIDES_SCHEMA = """
CREATE TABLE IF NOT EXISTS text_overrides (
    k VARCHAR(500) PRIMARY KEY,
    v TEXT
)
"""

COLUMNS = "id, ts, ip, user_agent, path, referrer, accept_language"


def _connect():
    return pymysql.connect(
        host=os.environ["DB_HOST"],
        port=int(os.environ.get("DB_PORT", "3306")),
        user=os.environ["DB_USER"],
        password=os.environ["DB_PASSWORD"],
        database=os.environ["DB_NAME"],
        cursorclass=pymysql.cursors.DictCursor,
        autocommit=True,
        connect_timeout=10,
    )


def init_db():
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(SCHEMA)
        cur.execute(IMAGES_SCHEMA)
        cur.execute(POSTS_SCHEMA)
        cur.execute(TIMER_SCHEMA)
        cur.execute(TEXT_OVERRIDES_SCHEMA)
        cur.execute(SETTINGS_SCHEMA)
        cur.execute(SANTA_SCHEMA)
        cur.execute(SANTA_PLAYERS_SCHEMA)
        cur.execute(
            "SELECT COUNT(*) AS c FROM information_schema.COLUMNS "
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'images' "
            "AND COLUMN_NAME = 'grp'"
        )
        if not cur.fetchone()["c"]:
            cur.execute(
                "ALTER TABLE images ADD COLUMN grp VARCHAR(40) NULL, "
                "ADD INDEX idx_images_grp (grp)"
            )


def record_visit(ip, user_agent, path, referrer, accept_language):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(
            "INSERT INTO visits (ip, user_agent, path, referrer, accept_language) VALUES (%s, %s, %s, %s, %s)",
            (ip, user_agent, path, referrer, accept_language),
        )


def list_visits(limit=100):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(f"SELECT {COLUMNS} FROM visits ORDER BY id DESC LIMIT %s", (limit,))
        rows = cur.fetchall()
        cur.execute("SELECT COUNT(*) AS n FROM visits")
        total = cur.fetchone()["n"]
    return {"total": total, "visits": rows}


def list_images(category=None):
    with _connect() as conn, conn.cursor() as cur:
        if category:
            cur.execute(
                "SELECT id, ts, category, caption, filename, grp FROM images WHERE category = %s ORDER BY id DESC",
                (category,),
            )
        else:
            cur.execute("SELECT id, ts, category, caption, filename, grp FROM images ORDER BY id DESC")
        return cur.fetchall()


def add_image(category, caption, filename, ip, grp=None):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(
            "INSERT INTO images (category, caption, filename, ip, grp) VALUES (%s, %s, %s, %s, %s)",
            (category, caption, filename, ip, grp),
        )
        image_id = cur.lastrowid
        cur.execute(
            "SELECT id, ts, category, caption, filename, grp FROM images WHERE id = %s",
            (image_id,),
        )
        return cur.fetchone()


def list_group(grp):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(
            "SELECT id, filename FROM images WHERE grp = %s ORDER BY id ASC",
            (grp,),
        )
        return cur.fetchall()


def delete_group(grp):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("DELETE FROM images WHERE grp = %s", (grp,))


def get_image(image_id):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("SELECT id, filename FROM images WHERE id = %s", (image_id,))
        return cur.fetchone()


def delete_image(image_id):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("DELETE FROM images WHERE id = %s", (image_id,))


def count_images():
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("SELECT COUNT(*) AS n FROM images")
        return cur.fetchone()["n"]


def count_recent_images_by_ip(ip):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(
            "SELECT COUNT(*) AS n FROM images WHERE ip = %s AND ts > NOW() - INTERVAL 1 HOUR",
            (ip,),
        )
        return cur.fetchone()["n"]


def list_posts():
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(
            "SELECT id, ts, CAST(UNIX_TIMESTAMP(ts)*1000 AS UNSIGNED) AS ts_ms, body FROM posts ORDER BY id DESC"
        )
        return cur.fetchall()


def add_post(body, ip):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("INSERT INTO posts (body, ip) VALUES (%s, %s)", (body, ip))
        post_id = cur.lastrowid
        cur.execute("SELECT id, ts, body FROM posts WHERE id = %s", (post_id,))
        return cur.fetchone()


def get_post(post_id):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("SELECT id FROM posts WHERE id = %s", (post_id,))
        return cur.fetchone()


def delete_post(post_id):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("DELETE FROM posts WHERE id = %s", (post_id,))


def count_recent_posts_by_ip(ip):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(
            "SELECT COUNT(*) AS n FROM posts WHERE ip = %s AND ts > NOW() - INTERVAL 1 HOUR",
            (ip,),
        )
        return cur.fetchone()["n"]


def get_timer():
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("SELECT label, started_at_ms FROM timer WHERE id = 1")
        return cur.fetchone()


def set_timer(label, started_at_ms):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(
            "INSERT INTO timer (id, label, started_at_ms) VALUES (1, %s, %s) "
            "ON DUPLICATE KEY UPDATE label = VALUES(label), started_at_ms = VALUES(started_at_ms)",
            (label, started_at_ms),
        )


def clear_timer():
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("DELETE FROM timer WHERE id = 1")


def list_overrides():
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("SELECT k, v FROM text_overrides")
        return {r["k"]: r["v"] for r in cur.fetchall()}


def set_overrides(overrides):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("DELETE FROM text_overrides")
        for k, v in overrides.items():
            cur.execute(
                "INSERT INTO text_overrides (k, v) VALUES (%s, %s) "
                "ON DUPLICATE KEY UPDATE v = VALUES(v)",
                (k[:500], v),
            )

def get_setting(key):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("SELECT v FROM site_settings WHERE k = %s", (key,))
        row = cur.fetchone()
        return row["v"] if row else None


def list_settings():
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("SELECT k, v FROM site_settings")
        return {r["k"]: r["v"] for r in cur.fetchall()}


def set_setting(key, value):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(
            "INSERT INTO site_settings (k, v) VALUES (%s, %s) "
            "ON DUPLICATE KEY UPDATE v = VALUES(v)",
            (key[:100], value),
        )

def create_santa_game(players, ip):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("INSERT INTO santa_games (ip) VALUES (%s)", (ip,))
        game_id = cur.lastrowid
        out = []
        for p in players:
            token = uuid.uuid4().hex
            cur.execute(
                "INSERT INTO santa_players (game_id, name, token, recipient) "
                "VALUES (%s, %s, %s, %s)",
                (game_id, p["name"][:200], token, p["recipient"][:200]),
            )
            out.append({"name": p["name"], "token": token})
        return {"game_id": game_id, "players": out}


def get_santa_player(token):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute(
            "SELECT name, recipient FROM santa_players WHERE token = %s",
            (token,),
        )
        return cur.fetchone()

def delete_santa_game(game_id):
    with _connect() as conn, conn.cursor() as cur:
        cur.execute("DELETE FROM santa_players WHERE game_id = %s", (game_id,))
        cur.execute("DELETE FROM santa_games WHERE id = %s", (game_id,))
