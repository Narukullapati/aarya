export const API_BASE: string = import.meta.env.VITE_API_BASE_URL ?? ''

export interface GalleryImage {
  id: number
  ts: string
  category: string
  caption: string
  grp?: string | null
  url: string
}

export function imageUrl(path: string): string {
  return `${API_BASE}${path}`
}

async function detail(r: Response): Promise<string> {
  const d = await r.json().catch(() => null)
  return (d && typeof d.detail === 'string' && d.detail) || `request failed: ${r.status}`
}

const TOKEN_KEY = 'aarya-edit-token'

export function getEditToken(): string {
  let t = sessionStorage.getItem(TOKEN_KEY)
  if (t === null) {
    t = window.prompt('password') ?? ''
    sessionStorage.setItem(TOKEN_KEY, t)
  }
  return t
}

export function clearEditToken() {
  sessionStorage.removeItem(TOKEN_KEY)
}

export function setEditToken(t: string) {
  sessionStorage.setItem(TOKEN_KEY, t)
}

function editHeaders(): Record<string, string> {
  return { 'X-Edit-Token': getEditToken() }
}

async function checkEdit(r: Response) {
  if (r.status === 401) {
    clearEditToken()
    throw new Error('wrong password')
  }
  if (!r.ok) throw new Error(await detail(r))
}

export function fmtEst(ms: number): string {
  return new Date(ms).toLocaleString('en-US', {
    timeZone: 'America/New_York',
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
    timeZoneName: 'short',
  })
}

export async function listImages(category: string): Promise<GalleryImage[]> {
  const r = await fetch(`${API_BASE}/api/images?category=${encodeURIComponent(category)}`)
  if (!r.ok) throw new Error(await detail(r))
  return (await r.json()).images
}

export async function uploadImage(
  category: string,
  caption: string,
  files: File[],
): Promise<GalleryImage[]> {
  const fd = new FormData()
  fd.append('category', category)
  fd.append('caption', caption)
  for (const f of files) fd.append('files', f)
  const r = await fetch(`${API_BASE}/api/images`, {
    method: 'POST',
    headers: editHeaders(),
    body: fd,
  })
  await checkEdit(r)
  return (await r.json()).images
}

export async function deleteImage(id: number): Promise<void> {
  const r = await fetch(`${API_BASE}/api/images/${id}`, {
    method: 'DELETE',
    headers: editHeaders(),
  })
  await checkEdit(r)
}

export async function deleteImageGroup(grp: string): Promise<void> {
  const r = await fetch(`${API_BASE}/api/images/group/${encodeURIComponent(grp)}`, {
    method: 'DELETE',
    headers: editHeaders(),
  })
  await checkEdit(r)
}

export interface TextPost {
  id: number
  ts: string
  ts_ms: number
  body: string
}

export async function listPosts(): Promise<TextPost[]> {
  const r = await fetch(`${API_BASE}/api/posts`)
  if (!r.ok) throw new Error(await detail(r))
  return (await r.json()).posts
}

export async function createPost(text: string): Promise<TextPost> {
  const r = await fetch(`${API_BASE}/api/posts`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...editHeaders() },
    body: JSON.stringify({ text }),
  })
  await checkEdit(r)
  return r.json()
}

export async function deletePost(id: number): Promise<void> {
  const r = await fetch(`${API_BASE}/api/posts/${id}`, {
    method: 'DELETE',
    headers: editHeaders(),
  })
  await checkEdit(r)
}

export interface TimerState {
  running: boolean
  label?: string
  started_at_ms?: number
}

export async function getTimer(): Promise<TimerState> {
  const r = await fetch(`${API_BASE}/api/timer`)
  if (!r.ok) throw new Error(await detail(r))
  return r.json()
}

export async function startTimer(label: string): Promise<TimerState> {
  const r = await fetch(`${API_BASE}/api/timer`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...editHeaders() },
    body: JSON.stringify({ label }),
  })
  await checkEdit(r)
  return r.json()
}

export async function stopTimer(): Promise<void> {
  const r = await fetch(`${API_BASE}/api/timer`, {
    method: 'DELETE',
    headers: editHeaders(),
  })
  await checkEdit(r)
}

export async function getTextOverrides(): Promise<Record<string, string>> {
  const r = await fetch(`${API_BASE}/api/text`)
  if (!r.ok) throw new Error(await detail(r))
  return (await r.json()).overrides ?? {}
}

export async function saveTextOverrides(
  overrides: Record<string, string>,
): Promise<void> {
  const r = await fetch(`${API_BASE}/api/text`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json', ...editHeaders() },
    body: JSON.stringify({ overrides }),
  })
  await checkEdit(r)
}

export async function checkEditToken(token: string): Promise<boolean> {
  const r = await fetch(`${API_BASE}/api/settings/check`, {
    headers: { 'X-Edit-Token': token },
  })
  if (r.status === 401) return false
  if (!r.ok) throw new Error(await detail(r))
  return true
}

export async function getSettings(): Promise<Record<string, unknown>> {
  const r = await fetch(`${API_BASE}/api/settings`)
  if (!r.ok) throw new Error(await detail(r))
  return (await r.json()).settings ?? {}
}

export async function putSettings(
  settings: Record<string, unknown>,
): Promise<void> {
  const r = await fetch(`${API_BASE}/api/settings`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json', ...editHeaders() },
    body: JSON.stringify({ settings }),
  })
  await checkEdit(r)
}

export async function createSantaGame(
  players: { name: string; recipient: string }[],
): Promise<{ game_id: number; players: { name: string; token: string }[] }> {
  const r = await fetch(`${API_BASE}/api/santa`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...editHeaders() },
    body: JSON.stringify({ players }),
  })
  await checkEdit(r)
  return r.json()
}

export async function deleteSantaGame(gameId: number): Promise<void> {
  const r = await fetch(`${API_BASE}/api/santa/game/${gameId}`, {
    method: 'DELETE',
    headers: editHeaders(),
  })
  await checkEdit(r)
}

export async function getSantaReveal(
  token: string,
): Promise<{ name: string; recipient: string }> {
  const r = await fetch(`${API_BASE}/api/santa/${encodeURIComponent(token)}`)
  if (!r.ok) throw new Error(await detail(r))
  return r.json()
}
