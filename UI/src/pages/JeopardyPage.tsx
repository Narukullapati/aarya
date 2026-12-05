import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { loadQuizData, type QuizQuestion } from '../quizdata'

const TEAMS_KEY = 'aarya-jeopardy-teams'
const LETTERS = ['a', 'b', 'c', 'd']

interface Team {
  name: string
  score: number
}

function storedTeams(): Team[] {
  try {
    const parsed = JSON.parse(localStorage.getItem(TEAMS_KEY) ?? '[]')
    if (Array.isArray(parsed)) {
      return parsed
        .filter((t) => t && typeof t.name === 'string' && t.name.trim())
        .map((t) => ({
          name: t.name,
          score: typeof t.score === 'number' ? t.score : 0,
        }))
    }
  } catch {
    // fall through to defaults
  }
  return [
    { name: 'team 1', score: 0 },
    { name: 'team 2', score: 0 },
  ]
}

export function JeopardyPage() {
  const [data, setData] = useState<{
    questions: QuizQuestion[]
    categories: string[]
  } | null>(null)

  useEffect(() => {
    loadQuizData()
      .then(setData)
      .catch(() => setData({ questions: [], categories: [] }))
  }, [])

  if (data === null) {
    return (
      <section className="work-page">
        <div className="work-inner">
          <div className="work-head">
            <h2>jeopardy</h2>
            <span>loading…</span>
          </div>
        </div>
      </section>
    )
  }
  return <JeopardyBoard questions={data.questions} categories={data.categories} />
}

function JeopardyBoard({
  questions,
  categories,
}: {
  questions: QuizQuestion[]
  categories: string[]
}) {
  const cats = useMemo(() => {
    const map = new Map<string, QuizQuestion[]>()
    for (const c of categories) map.set(c, [])
    for (const q of questions) {
      const c = q.category.trim() || 'misc'
      if (!map.has(c)) map.set(c, [])
      map.get(c)!.push(q)
    }
    return [...map.entries()].filter(([, qs]) => qs.length > 0)
  }, [questions, categories])

  const [used, setUsed] = useState<Set<number>>(new Set())
  const [teams, setTeams] = useState<Team[]>(storedTeams)
  const [newTeam, setNewTeam] = useState('')
  const [active, setActive] = useState<{ q: QuizQuestion; v: number } | null>(
    null,
  )
  const [picked, setPicked] = useState<number | null>(null)

  useEffect(() => {
    localStorage.setItem(TEAMS_KEY, JSON.stringify(teams))
  }, [teams])

  const maxRows = Math.max(0, ...cats.map(([, qs]) => qs.length))
  const done = questions.length > 0 && used.size === questions.length

  function addTeam() {
    const name = newTeam.trim()
    if (name && !teams.some((t) => t.name === name)) {
      setTeams((ts) => [...ts, { name, score: 0 }])
    }
    setNewTeam('')
  }

  function removeTeam(name: string) {
    setTeams((ts) => ts.filter((t) => t.name !== name))
  }

  function pick(ci: number) {
    if (!active || picked !== null) return
    setPicked(ci)
    setUsed((u) => new Set(u).add(active.q.id))
  }

  function award(name: string) {
    if (!active || picked === null) return
    const delta = picked === active.q.answer ? active.v : -active.v
    setTeams((ts) =>
      ts.map((t) => (t.name === name ? { ...t, score: t.score + delta } : t)),
    )
    setPicked(null)
    setActive(null)
  }

  function backToBoard() {
    setPicked(null)
    setActive(null)
  }

  if (questions.length === 0) {
    return (
      <section className="work-page">
        <div className="work-inner">
          <div className="work-head">
            <h2>jeopardy</h2>
            <span>empty</span>
          </div>
          <p className="gallery-note">
            no questions yet — add some in settings.
          </p>
        </div>
      </section>
    )
  }

  if (done) {
    return (
      <section className="work-page">
        <div className="work-inner">
          <div className="work-head">
            <h2>jeopardy</h2>
            <span>final</span>
          </div>
          <div className="quiz-result">
            {teams.length > 0 ? (
              <>
                <p className="big">
                  {[...teams].sort((a, b) => b.score - a.score)[0].name}
                </p>
                <p>wins!</p>
                <div className="jep-final-teams">
                  {[...teams]
                    .sort((a, b) => b.score - a.score)
                    .map((t) => (
                      <p key={t.name}>
                        {t.name}: {t.score}
                      </p>
                    ))}
                </div>
              </>
            ) : (
              <p className="big">done</p>
            )}
            <div className="quiz-actions center">
              <button
                className="add-btn"
                onClick={() => {
                  setUsed(new Set())
                  setTeams((ts) => ts.map((t) => ({ ...t, score: 0 })))
                }}
              >
                play again
              </button>
              <Link className="add-btn" to="/misc">
                back to misc
              </Link>
            </div>
          </div>
        </div>
      </section>
    )
  }

  if (active) {
    const { q } = active
    return (
      <section className="work-page">
        <div className="work-inner">
          <div className="work-head">
            <h2>{q.category.trim() || 'misc'}</h2>
            <span>{active.v} pts</span>
          </div>

          <div className="quiz-question">
            <p>{q.q}</p>
          </div>

          <div className="quiz-grid">
            {q.choices.map((c, ci) => {
              let cls = 'quiz-choice'
              if (picked !== null) {
                if (ci === q.answer) cls += ' right'
                else if (ci === picked) cls += ' wrong'
                else cls += ' dim'
              }
              return (
                <button
                  key={ci}
                  className={cls}
                  onClick={() => pick(ci)}
                  disabled={picked !== null}
                >
                  <span className="quiz-letter">{LETTERS[ci]}</span>
                  <span>{c}</span>
                </button>
              )
            })}
          </div>

          {picked !== null && (
            <>
              <div
                className={`quiz-feedback ${picked === q.answer ? 'right' : 'wrong'}`}
              >
                {picked === q.answer ? `+${active.v}` : `−${active.v}`}
              </div>
              <div className="jep-award">
                <span className="setting-label">award to:</span>
                {teams.map((t) => (
                  <button
                    key={t.name}
                    className="add-btn"
                    onClick={() => award(t.name)}
                  >
                    {t.name}{' '}
                    {picked === q.answer ? `+${active.v}` : `−${active.v}`}
                  </button>
                ))}
                {teams.length === 0 && (
                  <button className="add-btn" onClick={backToBoard}>
                    back to board
                  </button>
                )}
              </div>
            </>
          )}
        </div>
      </section>
    )
  }

  return (
    <section className="work-page">
      <div className="work-inner">
        <div className="work-head">
          <h2>jeopardy</h2>
          <span>{teams.length} teams</span>
        </div>

        <div className="jep-teams">
          {teams.map((t) => (
            <span className="quiz-cat-chip jep-team" key={t.name}>
              {t.name}: <b>{t.score}</b>
              <button
                onClick={() => removeTeam(t.name)}
                aria-label={`remove ${t.name}`}
              >
                ×
              </button>
            </span>
          ))}
          <input
            className="quiz-input jep-team-new"
            value={newTeam}
            placeholder="new team"
            onChange={(e) => setNewTeam(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                e.preventDefault()
                addTeam()
              }
            }}
          />
          <button className="add-btn" onClick={addTeam}>
            + add
          </button>
        </div>

        <div
          className="jeopardy-board"
          style={{ gridTemplateColumns: `repeat(${cats.length}, 1fr)` }}
        >
          {cats.map(([c]) => (
            <div className="jeopardy-cat" key={`h-${c}`}>
              {c}
            </div>
          ))}
          {Array.from({ length: maxRows }, (_, row) =>
            cats.map(([c, qs]) => {
              const q = qs[row]
              if (!q) return <div key={`${c}-${row}`} className="jeopardy-tile empty" />
              const v = 200 * (row + 1)
              const isUsed = used.has(q.id)
              return (
                <button
                  key={`${c}-${row}`}
                  className={`jeopardy-tile ${isUsed ? 'used' : ''}`}
                  disabled={isUsed}
                  onClick={() => setActive({ q, v })}
                >
                  {isUsed ? '·' : v}
                </button>
              )
            }),
          )}
        </div>
      </div>
    </section>
  )
}
