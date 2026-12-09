import { useEffect, useState } from 'react'
import { BrowserRouter, Route, Routes, useLocation } from 'react-router-dom'
import './App.css'
import { SiteHeader } from './components/SiteHeader'
import { SiteFooter } from './components/SiteFooter'
import { Home } from './pages/Home'
import { WorkPage } from './pages/WorkPage'
import { TextPage } from './pages/TextPage'
import { MiscPage } from './pages/MiscPage'
import { QuizPage } from './pages/QuizPage'
import { JeopardyPage } from './pages/JeopardyPage'
import { PKMNPage } from './pages/PKMNPage'
import { SantaPage, SantaReveal } from './pages/SantaPage'
import { SettingsPage } from './pages/SettingsPage'
import { API_BASE } from './api'
import { initTheme, loadRemoteTheme } from './theme'
import { loadOverrides, startOverrideObserver } from './textedit'

function Shell() {
  const location = useLocation()
  const [apiStatus, setApiStatus] = useState('checking…')
  // ?raw=1 = crawler iframe: no visit tracking, no text overrides
  const raw = location.search.includes('raw=1')

  useEffect(() => {
    initTheme()
    loadRemoteTheme()
    if (!raw) {
      loadOverrides()
      startOverrideObserver()
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  useEffect(() => {
    if (!API_BASE) {
      setApiStatus('not configured')
      return
    }
    fetch(`${API_BASE}/api/health`)
      .then((r) => (r.ok ? r.json() : Promise.reject(r.status)))
      .then((d) => setApiStatus(d.status ?? 'ok'))
      .catch(() => setApiStatus('unreachable'))
  }, [])

  useEffect(() => {
    if (!API_BASE || raw) return
    fetch(`${API_BASE}/api/track`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        path: location.pathname,
        referrer: document.referrer,
      }),
    }).catch(() => {})
  }, [location.pathname, raw])

  return (
    <>
      <div className="honeycomb" aria-hidden="true" />
      <div className="wrap">
        <SiteHeader />
        <main>
          <Routes>
            <Route path="/" element={<Home />} />
            <Route
              path="/fine-art"
              element={
                <WorkPage
                  title="fine art"
                  note="selected works"
                  category="fine-art"
                />
              }
            />
            <Route
              path="/design-projects"
              element={
                <WorkPage
                  title="design projects"
                  note="process & output"
                  category="design-projects"
                />
              }
            />
            <Route
              path="/photography"
              element={
                <TextPage title="the human error log" note="public entries" />
              }
            />
            <Route path="/misc" element={<MiscPage />} />
            <Route path="/quiz" element={<QuizPage />} />
            <Route path="/jeopardy" element={<JeopardyPage />} />
            <Route path="/pkmn" element={<PKMNPage />} />
            <Route path="/santa" element={<SantaPage />} />
            <Route path="/santa/t/:token" element={<SantaReveal />} />
            <Route path="/settings" element={<SettingsPage />} />
            <Route path="*" element={<Home />} />
          </Routes>
        </main>
        <SiteFooter apiStatus={apiStatus} />
      </div>
    </>
  )
}

function App() {
  return (
    <BrowserRouter>
      <Shell />
    </BrowserRouter>
  )
}

export default App
