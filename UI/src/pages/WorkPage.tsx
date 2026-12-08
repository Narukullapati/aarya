import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type FormEvent,
  type MouseEvent,
} from 'react'
import {
  deleteImage,
  deleteImageGroup,
  imageUrl,
  listImages,
  uploadImage,
  type GalleryImage,
} from '../api'

const MAX_WORDS = 100
const wordCount = (s: string) => (s.trim() ? s.trim().split(/\s+/).length : 0)

interface Post {
  key: string
  imgs: GalleryImage[]
  caption: string
}

function groupPosts(images: GalleryImage[]): Post[] {
  const map = new Map<string, GalleryImage[]>()
  for (const img of images) {
    const k = img.grp ?? `s${img.id}`
    if (!map.has(k)) map.set(k, [])
    map.get(k)!.push(img)
  }
  return [...map.entries()].map(([key, imgs]) => ({
    key,
    imgs: [...imgs].sort((a, b) => a.id - b.id),
    caption: imgs[0].caption,
  }))
}

export function WorkPage({
  title,
  note,
  category,
}: {
  title: string
  note: string
  category: string
}) {
  const [images, setImages] = useState<GalleryImage[]>([])
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>('loading')
  const [selected, setSelected] = useState<Post | null>(null)
  const [showForm, setShowForm] = useState(false)
  const [caption, setCaption] = useState('')
  const [files, setFiles] = useState<File[]>([])
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const fileInput = useRef<HTMLInputElement>(null)

  const posts = useMemo(() => groupPosts(images), [images])

  const refresh = useCallback(() => {
    listImages(category)
      .then((d) => {
        setImages(d)
        setStatus('ready')
      })
      .catch(() => setStatus('error'))
  }, [category])

  useEffect(() => {
    refresh()
  }, [refresh])

  const words = wordCount(caption)
  const overLimit = words > MAX_WORDS

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (files.length === 0 || overLimit || busy) return
    setBusy(true)
    setError('')
    try {
      await uploadImage(category, caption, files)
      setCaption('')
      setFiles([])
      if (fileInput.current) fileInput.current.value = ''
      setShowForm(false)
      refresh()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'upload failed')
    } finally {
      setBusy(false)
    }
  }

  async function remove(post: Post, e: MouseEvent) {
    e.stopPropagation()
    try {
      if (post.imgs[0].grp) await deleteImageGroup(post.imgs[0].grp)
      else await deleteImage(post.imgs[0].id)
      const ids = new Set(post.imgs.map((i) => i.id))
      setImages((prev) => prev.filter((i) => !ids.has(i.id)))
      if (selected?.key === post.key) setSelected(null)
    } catch {
      setError('delete failed')
    }
  }

  return (
    <section className="work-page">
      <div className="work-inner">
        <div className="work-head">
          <h2>{title}</h2>
          <div className="work-head-right">
            <button className="add-btn" onClick={() => setShowForm((v) => !v)}>
              {showForm ? 'close' : '+ add image'}
            </button>
            <span>{note}</span>
          </div>
        </div>

        {showForm && (
          <form className="upload-form" onSubmit={submit}>
            <input
              ref={fileInput}
              type="file"
              accept="image/*"
              multiple
              onChange={(e) => setFiles(Array.from(e.target.files ?? []))}
            />
            {files.length > 0 && (
              <span className="word-count">
                {files.length} image{files.length === 1 ? '' : 's'} selected
              </span>
            )}
            <textarea
              value={caption}
              onChange={(e) => setCaption(e.target.value)}
              placeholder="caption (max 100 words)"
              rows={3}
            />
            <div className="upload-row">
              <span className={overLimit ? 'word-count over' : 'word-count'}>
                {words}/{MAX_WORDS} words
              </span>
              <button
                type="submit"
                disabled={files.length === 0 || overLimit || busy}
              >
                {busy ? 'uploading…' : 'upload'}
              </button>
            </div>
            {error && <p className="upload-error">{error}</p>}
          </form>
        )}

        {status === 'error' && (
          <p className="gallery-note">couldn't reach the api</p>
        )}
        {status === 'ready' && posts.length === 0 && (
          <p className="gallery-note">no images yet — add one</p>
        )}

        <div className="work-grid">
          {posts.map((post) => (
            <WorkTile
              key={post.key}
              post={post}
              onOpen={() => setSelected(post)}
              onDelete={(e) => remove(post, e)}
            />
          ))}
        </div>
      </div>

      {selected && (
        <Lightbox post={selected} onClose={() => setSelected(null)} />
      )}
    </section>
  )
}

// ---------- tile + carousel ----------

function WorkTile({
  post,
  onOpen,
  onDelete,
}: {
  post: Post
  onOpen: () => void
  onDelete: (e: MouseEvent) => void
}) {
  const [i, setI] = useState(0)
  const n = post.imgs.length
  const img = post.imgs[Math.min(i, n - 1)]

  return (
    <div className="work-tile has-image" onClick={onOpen}>
      <div className="tile-bar" />
      <img src={imageUrl(img.url)} alt={post.caption || 'image'} loading="lazy" />
      {n > 1 && (
        <>
          <button
            className="car-btn car-prev"
            onClick={(e) => {
              e.stopPropagation()
              setI((v) => (v - 1 + n) % n)
            }}
            aria-label="previous image"
          >
            ‹
          </button>
          <button
            className="car-btn car-next"
            onClick={(e) => {
              e.stopPropagation()
              setI((v) => (v + 1) % n)
            }}
            aria-label="next image"
          >
            ›
          </button>
          <div className="car-dots" onClick={(e) => e.stopPropagation()}>
            {post.imgs.map((_, di) => (
              <span key={di} className={`car-dot ${di === i ? 'on' : ''}`} />
            ))}
          </div>
          <span className="car-count">
            {i + 1}/{n}
          </span>
        </>
      )}
      <button
        className="tile-delete"
        onClick={onDelete}
        aria-label="delete post"
        title="delete"
      >
        ×
      </button>
      {post.caption && <div className="tile-caption">{post.caption}</div>}
    </div>
  )
}

function Lightbox({ post, onClose }: { post: Post; onClose: () => void }) {
  const [i, setI] = useState(0)
  const n = post.imgs.length
  const img = post.imgs[Math.min(i, n - 1)]

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose()
      if (e.key === 'ArrowLeft') setI((v) => (v - 1 + n) % n)
      if (e.key === 'ArrowRight') setI((v) => (v + 1) % n)
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [n, onClose])

  return (
    <div className="lightbox" onClick={onClose}>
      <button className="lightbox-close" onClick={onClose} aria-label="close">
        ×
      </button>
      {n > 1 && (
        <>
          <button
            className="car-btn car-prev"
            onClick={(e) => {
              e.stopPropagation()
              setI((v) => (v - 1 + n) % n)
            }}
            aria-label="previous image"
          >
            ‹
          </button>
          <button
            className="car-btn car-next"
            onClick={(e) => {
              e.stopPropagation()
              setI((v) => (v + 1) % n)
            }}
            aria-label="next image"
          >
            ›
          </button>
        </>
      )}
      <img
        src={imageUrl(img.url)}
        alt={post.caption || 'image'}
        onClick={(e) => {
          e.stopPropagation()
          if (n > 1) setI((v) => (v + 1) % n)
        }}
      />
      {n > 1 && (
        <div className="car-dots lightbox-dots">
          {post.imgs.map((_, di) => (
            <span key={di} className={`car-dot ${di === i ? 'on' : ''}`} />
          ))}
        </div>
      )}
      {post.caption && <p className="lightbox-caption">{post.caption}</p>}
    </div>
  )
}
