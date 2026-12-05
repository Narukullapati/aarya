import { getSettings, putSettings } from './api'

export interface QuizQuestion {
  id: number
  q: string
  choices: string[]
  answer: number
  category: string
}

export interface QuizData {
  questions: QuizQuestion[]
  categories: string[]
}

const CACHE_KEY = 'aarya-quiz-cache'
// legacy localStorage keys — used as fallback/seed before the move to server
const LEGACY_Q = 'aarya-quiz-questions'
const LEGACY_C = 'aarya-quiz-categories'

export const DEFAULT_QUESTIONS: QuizQuestion[] = [
  {
    id: 1,
    q: 'what is the site accent color by default?',
    choices: ['red', 'green', 'blue', 'purple'],
    answer: 1,
    category: 'this site',
  },
  {
    id: 2,
    q: 'how many links are in the top nav?',
    choices: ['two', 'three', 'four', 'six'],
    answer: 2,
    category: 'this site',
  },
  {
    id: 3,
    q: 'what graphic style is the smileys option based on?',
    choices: ['flames', 'hexagons', 'a band logo', 'pixel art'],
    answer: 2,
    category: 'graphics',
  },
]

function cleanQuestions(raw: unknown): QuizQuestion[] {
  if (!Array.isArray(raw)) return []
  return raw
    .filter((p) => p && typeof p.q === 'string' && Array.isArray(p.choices))
    .map((p) => ({
      id: typeof p.id === 'number' ? p.id : 0,
      q: p.q,
      choices: p.choices.map((c: unknown) => String(c ?? '')),
      answer: typeof p.answer === 'number' ? p.answer : 0,
      category: typeof p.category === 'string' ? p.category : '',
    }))
}

function cleanCats(raw: unknown): string[] {
  return Array.isArray(raw)
    ? raw.filter((c): c is string => typeof c === 'string' && c.trim() !== '')
    : []
}

// local fallback chain: cache -> legacy keys -> defaults
function localData(): QuizData | null {
  for (const key of [CACHE_KEY]) {
    try {
      const raw = localStorage.getItem(key)
      if (raw) {
        const d = JSON.parse(raw)
        if (d && Array.isArray(d.questions)) {
          return {
            questions: cleanQuestions(d.questions),
            categories: cleanCats(d.categories),
          }
        }
      }
    } catch {
      // ignore
    }
  }
  try {
    const q = localStorage.getItem(LEGACY_Q)
    const c = localStorage.getItem(LEGACY_C)
    if (q) {
      return {
        questions: cleanQuestions(JSON.parse(q)),
        categories: c ? cleanCats(JSON.parse(c)) : [],
      }
    }
  } catch {
    // ignore
  }
  return null
}

export async function loadQuizData(): Promise<QuizData> {
  const local = localData()
  try {
    const q = (await getSettings()).quiz as
      | { questions?: unknown; categories?: unknown }
      | undefined
    if (q && Array.isArray(q.questions) && q.questions.length > 0) {
      const data: QuizData = {
        questions: cleanQuestions(q.questions),
        categories: cleanCats(q.categories),
      }
      localStorage.setItem(CACHE_KEY, JSON.stringify(data))
      return data
    }
  } catch {
    // API down — fall back to local
  }
  return local ?? { questions: DEFAULT_QUESTIONS, categories: [] }
}

// initial value for the settings editor: prefer local (unsaved work) then
// fetch merges in. Settings page calls loadQuizData() too.
export function localQuizData(): QuizData {
  return localData() ?? { questions: DEFAULT_QUESTIONS, categories: [] }
}

export async function saveQuizData(data: QuizData): Promise<void> {
  await putSettings({
    quiz: { questions: data.questions, categories: data.categories },
  })
  localStorage.setItem(CACHE_KEY, JSON.stringify(data))
}
