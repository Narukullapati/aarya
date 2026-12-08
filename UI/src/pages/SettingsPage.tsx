import { useEffect, useRef, useState } from 'react'
import { ColorPicker } from '../components/ColorPicker'
import {
  checkEditToken,
  putSettings,
  setEditToken,
  getTextOverrides,
} from '../api'
import {
  resetTheme,
  setGraphic,
  storedGraphic,
  storedHex,
  THEME,
  type Graphic,
} from '../theme'
import { getOverrides, replaceOverrides, saveOverrides } from '../textedit'
import {
  loadQuizData,
  saveQuizData,
  type QuizData,
  type QuizQuestion,
} from '../quizdata'

const UNLOCK_KEY = 'aarya-settings-unlocked'
const LETTERS = ['a', 'b', 'c', 'd']

// routes crawled for editable texts — game pages excluded so question/player
// data isn't accidentally managed through the text editor
const TEXT_ROUTES = [
  '/',
  '/fine-art',
  '/design-projects',
  '/photography',
  '/misc',
  '/pkmn',
]

function collectTexts(doc: Document): string[] {
  const out: string[] = []
  const walker = doc.createTreeWalker(doc.body, NodeFilter.SHOW_TEXT)
  let n: Node | null
  while ((n = walker.nextNode())) {
    const el = n.parentElement
    if (!el) continue
    if (
      el.closest(
        'script,style,svg,input,textarea,select,[contenteditable="true"]',
      )
    )
      continue
    const t = (n.nodeValue ?? '').trim()
    if (t) out.push(t)
  }
  return out
}

export function SettingsPage() {
  const [unlocked, setUnlocked] = useState(
    () => sessionStorage.getItem(UNLOCK_KEY) === '1',
  )
  const [checking, setChecking] = useState(false)

  async function unlock() {
    const pw = window.prompt('enter the settings password')
    if (pw === null || pw === '') return
    setChecking(true)
    try {
      if (await checkEditToken(pw)) {
        setEditToken(pw)
        sessionStorage.setItem(UNLOCK_KEY, '1')
        setUnlocked(true)
      } else {
        window.alert('wrong password')
      }
    } catch (err) {
      window.alert(err instanceof Error ? err.message : 'check failed')
    } finally {
      setChecking(false)
    }
  }

  if (!unlocked) {
    return (
      <section className="work-page">
        <div className="work-inner">
          <div className="work-head">
            <h2>settings</h2>
            <span>locked</span>
          </div>
          <div className="settings-card">
            <p className="gallery-note">this area is password protected.</p>
            <button
              className="quiz-me-btn"
              onClick={unlock}
              disabled={checking}
            >
              {checking ? 'checking…' : 'unlock'}
            </button>
          </div>
        </div>
      </section>
    )
  }

  return <SettingsPanel />
}

function SettingsPanel() {
  return (
    <section className="work-page">
      <div className="work-inner">
        <div className="work-head">
          <h2>settings</h2>
          <span>global</span>
        </div>
        <AppearanceSection />
        <TextsSection />
        <QuizSection />
      </div>
    </section>
  )
}

// ---------- appearance ----------

function AppearanceSection() {
  const [resetId, setResetId] = useState(0)
  const [graphic, setGraphicState] = useState<Graphic>(storedGraphic())
  const [status, setStatus] = useState<'idle' | 'saving' | 'saved' | 'error'>(
    'idle',
  )
  const timer = useRef<number | undefined>(undefined)

  // pickers apply instantly to the page; debounce the global save so dragging
  // the picker doesn't spam PUTs
  function dirty() {
    setStatus('saving')
    window.clearTimeout(timer.current)
    timer.current = window.setTimeout(save, 1200)
  }

  async function save() {
    setStatus('saving')
    try {
      await putSettings({
        theme: {
          accent: storedHex('accent'),
          main: storedHex('main'),
          graphic,
        },
      })
      setStatus('saved')
    } catch {
      setStatus('error')
    }
  }

  async function reset() {
    resetTheme()
    setGraphicState('hexagons')
    setResetId((i) => i + 1)
    try {
      await putSettings({
        theme: {
          accent: THEME.accent.def,
          main: THEME.main.def,
          graphic: 'hexagons',
        },
      })
    } catch (err) {
      window.alert(err instanceof Error ? err.message : 'reset failed')
    }
  }

  return (
    <div className="settings-card">
      <h3>appearance</h3>
      <div className="settings-row">
        <div className="settings-col">
          <div className="setting">
            <span className="setting-label">Accent Color</span>
            <ColorPicker key={`a${resetId}`} slot="accent" onChange={dirty} />
          </div>
          <div className="setting">
            <span className="setting-label">Main Color</span>
            <ColorPicker key={`m${resetId}`} slot="main" onChange={dirty} />
          </div>
        </div>
        <div className="settings-col">
          <div className="setting">
            <span className="setting-label">Front Graphic</span>
            <select
              className="graphic-select"
              value={graphic}
              onChange={(e) => {
                const g = e.target.value as Graphic
                setGraphicState(g)
                setGraphic(g)
                dirty()
              }}
            >
              <option value="hexagons">hexagons</option>
              <option value="smileys">smileys</option>
            </select>
          </div>
        </div>
      </div>
      <div className="quiz-actions">
        <span className="setting-label">
          {status === 'saving'
            ? 'saving…'
            : status === 'saved'
              ? 'saved globally ✓'
              : status === 'error'
                ? 'save failed — try again'
                : 'changes save automatically'}
        </span>
        <button className="reset-colors" onClick={reset}>
          reset to default
        </button>
      </div>
    </div>
  )
}

// ---------- site text ----------

function TextsSection() {
  const [texts, setTexts] = useState<string[] | null>(null)
  const [vals, setVals] = useState<Record<string, string>>({})
  const [saving, setSaving] = useState(false)
  const seen = useRef(new Set<string>())

  useEffect(() => {
    let dead = false
    getTextOverrides()
      .then((o) => {
        if (!dead) replaceOverrides(o)
      })
      .catch(() => {})
    return () => {
      dead = true
    }
  }, [])

  function collectFromIframe(doc: Document) {
    const found = collectTexts(doc).filter(
      (t) => !seen.current.has(t) && seen.current.add(t),
    )
    if (found.length) {
      setTexts((ts) => [...(ts ?? []), ...found])
    } else {
      setTexts((ts) => ts ?? [])
    }
  }

  async function save() {
    setSaving(true)
    try {
      const next = { ...getOverrides() }
      for (const k of texts ?? []) {
        const v = (vals[k] ?? next[k] ?? k).trim()
        if (v && v !== k) next[k] = v
        else delete next[k]
      }
      replaceOverrides(next)
      await saveOverrides()
      window.alert('texts saved — live for everyone')
    } catch (err) {
      window.alert(err instanceof Error ? err.message : 'save failed')
    } finally {
      setSaving(false)
    }
  }

  const overrides = getOverrides()

  return (
    <div className="settings-card">
      <h3>site text</h3>
      <p className="gallery-note">
        edit any text on the site — blank or unchanged = keep original.
      </p>

      {/* hidden crawlers: ?raw=1 disables tracking + overrides inside */}
      {TEXT_ROUTES.map((r) => (
        <iframe
          key={r}
          src={`${r}?raw=1`}
          title={`crawl ${r}`}
          style={{ display: 'none' }}
          onLoad={(e) => {
            const doc = e.currentTarget.contentDocument
            if (doc) window.setTimeout(() => collectFromIframe(doc), 1200)
          }}
        />
      ))}

      <div className="text-list">
        {texts === null && <p className="gallery-note">scanning pages…</p>}
        {texts?.map((t) => (
          <div className="text-row" key={t}>
            <span className="text-orig" title={t}>
              {t.length > 60 ? `${t.slice(0, 60)}…` : t}
            </span>
            <input
              className="quiz-input"
              value={vals[t] ?? overrides[t] ?? t}
              onChange={(e) =>
                setVals((v) => ({ ...v, [t]: e.target.value }))
              }
            />
          </div>
        ))}
      </div>

      <div className="quiz-actions">
        <button
          className="add-btn"
          onClick={save}
          disabled={saving || texts === null}
        >
          {saving ? 'saving…' : 'save texts'}
        </button>
      </div>
    </div>
  )
}

// ---------- quiz + jeopardy settings ----------

function QuizSection() {
  const [data, setData] = useState<QuizData | null>(null)
  const [newCat, setNewCat] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    loadQuizData()
      .then(setData)
      .catch(() => setData({ questions: [], categories: [] }))
  }, [])

  if (data === null) {
    return (
      <div className="settings-card">
        <h3>quiz questions</h3>
        <p className="gallery-note">loading…</p>
      </div>
    )
  }

  const { questions, categories: cats } = data
  const patch = (p: Partial<QuizData>) => setData({ ...data, ...p })

  function addCat() {
    const c = newCat.trim()
    if (c && !cats.includes(c)) patch({ categories: [...cats, c] })
    setNewCat('')
  }

  function removeCat(c: string) {
    patch({
      categories: cats.filter((x) => x !== c),
      questions: questions.map((q) =>
        q.category === c ? { ...q, category: '' } : q,
      ),
    })
  }

  const update = (id: number, p: Partial<QuizQuestion>) =>
    patch({
      questions: questions.map((q) => (q.id === id ? { ...q, ...p } : q)),
    })

  const setChoice = (id: number, i: number, v: string) =>
    patch({
      questions: questions.map((q) =>
        q.id === id
          ? { ...q, choices: q.choices.map((c, ci) => (ci === i ? v : c)) }
          : q,
      ),
    })

  const add = () =>
    patch({
      questions: [
        ...questions,
        {
          id: Math.max(0, ...questions.map((q) => q.id)) + 1,
          q: '',
          choices: ['', '', '', ''],
          answer: 0,
          category: '',
        },
      ],
    })

  const remove = (id: number) =>
    patch({ questions: questions.filter((q) => q.id !== id) })

  async function save() {
    setSaving(true)
    try {
      await saveQuizData(data!)
      window.alert('quiz saved — live for everyone')
    } catch (err) {
      window.alert(err instanceof Error ? err.message : 'save failed')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="settings-card">
      <h3>quiz questions</h3>
      <span className="setting-label">{questions.length} questions</span>

      <h3 style={{ marginTop: 24 }}>jeopardy categories</h3>
      <div className="quiz-cats">
        <div className="quiz-cat-list">
          {cats.map((c) => (
            <span className="quiz-cat-chip" key={c}>
              {c}
              <button onClick={() => removeCat(c)} aria-label={`remove ${c}`}>
                ×
              </button>
            </span>
          ))}
          <input
            className="quiz-input quiz-cat-new"
            value={newCat}
            placeholder="new category"
            onChange={(e) => setNewCat(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                e.preventDefault()
                addCat()
              }
            }}
          />
          <button className="add-btn" onClick={addCat}>
            + add
          </button>
        </div>
      </div>

      {questions.map((q, qi) => (
        <div className="quiz-edit-card" key={q.id}>
          <div className="quiz-edit-head">
            <span>question {qi + 1}</span>
            <button className="add-btn" onClick={() => remove(q.id)}>
              delete
            </button>
          </div>
          <input
            className="quiz-input"
            value={q.q}
            placeholder="question text"
            onChange={(e) => update(q.id, { q: e.target.value })}
          />
          <select
            className="graphic-select quiz-cat-select"
            value={q.category}
            onChange={(e) => update(q.id, { category: e.target.value })}
          >
            <option value="">misc</option>
            {cats.map((c) => (
              <option key={c} value={c}>
                {c}
              </option>
            ))}
          </select>
          <div className="quiz-choices-edit">
            {q.choices.map((c, i) => (
              <label key={i} className="quiz-choice-edit">
                <input
                  type="radio"
                  name={`ans-${q.id}`}
                  checked={q.answer === i}
                  onChange={() => update(q.id, { answer: i })}
                />
                <span>{LETTERS[i]}</span>
                <input
                  className="quiz-input"
                  value={c}
                  placeholder={`choice ${LETTERS[i]}`}
                  onChange={(e) => setChoice(q.id, i, e.target.value)}
                />
              </label>
            ))}
          </div>
        </div>
      ))}

      <div className="quiz-actions">
        <button className="add-btn" onClick={add}>
          + add question
        </button>
        <button className="add-btn" onClick={save} disabled={saving}>
          {saving ? 'saving…' : 'save quiz'}
        </button>
      </div>
    </div>
  )
}
