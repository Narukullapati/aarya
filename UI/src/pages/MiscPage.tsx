import { Link, useNavigate } from 'react-router-dom'

export function MiscPage() {
  const navigate = useNavigate()

  return (
    <section className="work-page">
      <div className="work-inner">
        <div className="work-head">
          <h2>misc</h2>
          <span>extras</span>
        </div>

        <div className="settings-card">
          <div className="setting">
            <span className="setting-label">Quiz</span>
            <button className="quiz-me-btn" onClick={() => navigate('/quiz')}>
              Quiz me!
            </button>
          </div>

          <div className="setting">
            <span className="setting-label">Game</span>
            <Link className="quiz-me-btn" to="/pkmn">
              PKMN Imposter
            </Link>
          </div>

          <div className="setting">
            <span className="setting-label">Game</span>
            <Link className="quiz-me-btn" to="/santa">
              Secret Santa
            </Link>
          </div>
        </div>
      </div>
    </section>
  )
}
