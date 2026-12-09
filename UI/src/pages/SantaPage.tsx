import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { createSantaGame, deleteSantaGame, getSantaReveal } from '../api'

interface GamePlayer {
  name: string
  recipient: string
  token: string
}

interface Game {
  players: GamePlayer[]
}

interface SavedGame {
  id?: number
  ts: number
  players: { name: string; token: string }[]
}

const SAVED_KEY = 'aarya-santa-games'

function savedGames(): SavedGame[] {
  try {
    const raw = JSON.parse(localStorage.getItem(SAVED_KEY) ?? '[]')
    return Array.isArray(raw) ? raw : []
  } catch {
    return []
  }
}

// random derangement: nobody gets themselves, and for 4+ players no two
// people end up gifting each other
function santaPairs(n: number): number[] {
  for (let t = 0; t < 2000; t++) {
    const perm = [...Array(n).keys()]
    for (let i = n - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1))
      ;[perm[i], perm[j]] = [perm[j], perm[i]]
    }
    if (perm.some((r, i) => r === i)) continue
    if (n >= 4 && perm.some((r, i) => perm[r] === i)) continue
    return perm
  }
  return [...Array(n).keys()].map((i) => (i + 1) % n)
}

export function SantaPage() {
  const [names, setNames] = useState<string[]>(['', '', ''])
  const [game, setGame] = useState<Game | null>(null)
  const [revealed, setRevealed] = useState<Set<number>>(new Set())
  const [copied, setCopied] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [saved, setSaved] = useState<SavedGame[]>(savedGames)

  const playerCount = names.map((n) => n.trim()).filter(Boolean).length

  async function removeSaved(g: SavedGame, gi: number) {
    if (!window.confirm(`delete this game${g.id ? ' for everyone' : ' from this device'}?`))
      return
    if (g.id !== undefined) {
      try {
        await deleteSantaGame(g.id)
      } catch (err) {
        window.alert(err instanceof Error ? err.message : 'delete failed')
        return
      }
    }
    const next = saved.filter((_, i) => i !== gi)
    localStorage.setItem(SAVED_KEY, JSON.stringify(next))
    setSaved(next)
  }

  function setName(i: number, v: string) {
    setNames((ns) => ns.map((n, ni) => (ni === i ? v : n)))
  }

  function addRow() {
    setNames((ns) => [...ns, ''])
  }

  function removeRow(i: number) {
    setNames((ns) => (ns.length > 3 ? ns.filter((_, ni) => ni !== i) : ns))
  }

  async function start() {
    const players = names.map((n) => n.trim()).filter(Boolean)
    if (players.length < 3) {
      window.alert('secret santa needs at least 3 players')
      return
    }
    setBusy(true)
    try {
      const recips = santaPairs(players.length)
      const pairs = players.map((name, i) => ({
        name,
        recipient: players[recips[i]],
      }))
      const res = await createSantaGame(pairs)
      setGame({
        players: pairs.map((p, i) => ({ ...p, token: res.players[i].token })),
      })
      setRevealed(new Set())
      const next = [
        { id: res.game_id, ts: Date.now(), players: res.players },
        ...saved,
      ].slice(0, 20)
      localStorage.setItem(SAVED_KEY, JSON.stringify(next))
      setSaved(next)
    } catch (err) {
      window.alert(err instanceof Error ? err.message : 'could not save game')
    } finally {
      setBusy(false)
    }
  }

  function copyLink(token: string) {
    const url = `${window.location.origin}/santa/t/${token}`
    navigator.clipboard
      .writeText(url)
      .then(() => setCopied(token))
      .catch(() => window.prompt('copy this link', url))
  }

  if (game) {
    return (
      <section className="work-page">
        <div className="work-inner">
          <div className="work-head">
            <h2>secret santa</h2>
            <span>{game.players.length} players</span>
          </div>

          <div className="santa-links">
            <p className="gallery-note pkmn-note">
              send each person their private link — it only shows their own
              assignment. works on any device, any day.
            </p>
            {game.players.map((p) => (
              <div className="santa-link-row" key={p.token}>
                <span className="santa-link-name">{p.name}</span>
                <button
                  className="add-btn"
                  onClick={() => copyLink(p.token)}
                >
                  {copied === p.token ? 'copied!' : 'copy link'}
                </button>
              </div>
            ))}
          </div>

          <p className="gallery-note pkmn-note">
            or pass the phone — tap a card to reveal, tap again to hide.
          </p>

          <div className="pkmn-grid">
            {game.players.map((p, i) => {
              const r = revealed.has(i)
              return (
                <button
                  key={i}
                  className={`pkmn-card ${r ? 'revealed' : ''}`}
                  onClick={() =>
                    setRevealed((s) => {
                      const n = new Set(s)
                      if (n.has(i)) n.delete(i)
                      else n.add(i)
                      return n
                    })
                  }
                >
                  <span className="pkmn-name">{p.name}</span>
                  {r ? (
                    <>
                      <span className="santa-gift" aria-hidden="true">
                        🎁
                      </span>
                      <span className="pkmn-value">
                        you are buying for {p.recipient}
                      </span>
                    </>
                  ) : (
                    <span className="pkmn-value">?</span>
                  )}
                </button>
              )
            })}
          </div>

          <div className="quiz-actions center">
            <button className="add-btn" onClick={() => setGame(null)}>
              new game
            </button>
            <Link className="add-btn" to="/misc">
              back to misc
            </Link>
          </div>
        </div>
      </section>
    )
  }

  return (
    <section className="work-page">
      <div className="work-inner">
        <div className="work-head">
          <h2>secret santa</h2>
          <span>{playerCount} players</span>
        </div>

        <p className="gallery-note pkmn-note">
          enter everyone's names — each person gets a private link to see who
          they're buying for (needs the site password to create).
        </p>

        <div className="pkmn-setup">
          {names.map((n, i) => (
            <div className="pkmn-row" key={i}>
              <input
                className="quiz-input"
                value={n}
                placeholder={`player ${i + 1}`}
                onChange={(e) => setName(i, e.target.value)}
              />
              {names.length > 3 && (
                <button
                  className="pkmn-remove"
                  onClick={() => removeRow(i)}
                  aria-label={`remove player ${i + 1}`}
                >
                  ×
                </button>
              )}
            </div>
          ))}

          <div className="quiz-actions">
            <button className="add-btn" onClick={addRow}>
              + add player
            </button>
            <button className="add-btn" onClick={start} disabled={busy}>
              {busy ? 'creating…' : 'start'}
            </button>
          </div>
        </div>

        {saved.length > 0 && (
          <div className="santa-links">
            <h3>saved games</h3>
            {saved.map((g, gi) => (
              <div key={gi}>
                <div className="santa-saved-head">
                  <span className="setting-label">
                    {new Date(g.ts).toLocaleDateString()}
                  </span>
                  <button
                    className="add-btn santa-del"
                    onClick={() => removeSaved(g, gi)}
                  >
                    delete
                  </button>
                </div>
                {g.players.map((p) => (
                  <div className="santa-link-row" key={p.token}>
                    <span className="santa-link-name">{p.name}</span>
                    <button
                      className="add-btn"
                      onClick={() => copyLink(p.token)}
                    >
                      {copied === p.token ? 'copied!' : 'copy link'}
                    </button>
                  </div>
                ))}
              </div>
            ))}
          </div>
        )}
      </div>
    </section>
  )
}

// ---------- private reveal link ----------

export function SantaReveal() {
  const { token } = useParams()
  const [data, setData] = useState<{
    name: string
    recipient: string
  } | null>(null)
  const [error, setError] = useState(false)
  const [shown, setShown] = useState(false)

  useEffect(() => {
    if (!token) return
    getSantaReveal(token)
      .then(setData)
      .catch(() => setError(true))
  }, [token])

  return (
    <section className="work-page">
      <div className="work-inner">
        <div className="work-head">
          <h2>secret santa</h2>
          <span>private reveal</span>
        </div>

        {error && (
          <p className="gallery-note">this link is invalid or expired.</p>
        )}

        {data && (
          <button
            className={`pkmn-card santa-reveal-card ${shown ? 'revealed' : ''}`}
            onClick={() => setShown((v) => !v)}
          >
            <span className="pkmn-name">{data.name}</span>
            {shown ? (
              <>
                <span className="santa-gift" aria-hidden="true">
                  🎁
                </span>
                <span className="pkmn-value">
                  you are buying for {data.recipient}
                </span>
              </>
            ) : (
              <span className="pkmn-value">tap to reveal</span>
            )}
          </button>
        )}

        {!data && !error && <p className="gallery-note">loading…</p>}

        {data && (
          <p className="gallery-note pkmn-note">
            keep this link private — anyone who opens it sees your assignment.
          </p>
        )}
      </div>
    </section>
  )
}
