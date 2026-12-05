import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { loadQuizData, type QuizQuestion } from '../quizdata'

const LETTERS = ['a', 'b', 'c', 'd']

export function QuizPage() {
  const [questions, setQuestions] = useState<QuizQuestion[] | null>(null)

  useEffect(() => {
    loadQuizData()
      .then((d) => setQuestions(d.questions))
      .catch(() => setQuestions([]))
  }, [])

  if (questions === null) {
    return (
      <section className="work-page">
        <div className="work-inner">
          <div className="work-head">
            <h2>quiz</h2>
            <span>loading…</span>
          </div>
        </div>
      </section>
    )
  }
  return <QuizPlayer questions={questions} />
}

// ---------- play mode ----------

function QuizPlayer({ questions }: { questions: QuizQuestion[] }) {
  const [i, setI] = useState(0)
  const [score, setScore] = useState(0)
  const [picked, setPicked] = useState<number | null>(null)

  if (questions.length === 0) {
    return (
      <section className="work-page">
        <div className="work-inner">
          <div className="work-head">
            <h2>quiz</h2>
            <span>empty</span>
          </div>
          <p className="gallery-note">
            no questions yet — add some in settings.
          </p>
        </div>
      </section>
    )
  }

  if (i >= questions.length) {
    return (
      <section className="work-page">
        <div className="work-inner">
          <div className="work-head">
            <h2>quiz</h2>
            <span>done</span>
          </div>
          <div className="quiz-result">
            <p className="big">
              {score}/{questions.length}
            </p>
            <p>{score === questions.length ? 'perfect' : 'not bad'}</p>
            <div className="quiz-actions center">
              <button
                className="add-btn"
                onClick={() => {
                  setI(0)
                  setScore(0)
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

  const q = questions[i]

  function pick(ci: number) {
    if (picked !== null) return
    setPicked(ci)
    if (ci === q.answer) setScore((s) => s + 1)
    window.setTimeout(() => {
      setPicked(null)
      setI((v) => v + 1)
    }, 1400)
  }

  return (
    <section className="work-page">
      <div className="work-inner">
        <div className="work-head">
          <h2>quiz</h2>
          <span>
            {i + 1} / {questions.length}
          </span>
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
          <div
            className={`quiz-feedback ${picked === q.answer ? 'right' : 'wrong'}`}
          >
            {picked === q.answer ? 'correct!' : 'incorrect'}
          </div>
        )}
      </div>
    </section>
  )
}
