// What a page of Doppio's on a phone does by itself (KE-238): it is light or dark as picked, opens
// one of the pictures over the others, keeps the size of the cards, lets some be picked and
// deleted, and asks before it deletes or stops. When the Karoo is gone it says so, and goes on once
// it is back. Without it the page is as the phone is, every link opens a page of its own, and
// nothing can be deleted.
const kept = (name, value) => {
  try {
    if (value === undefined) return localStorage.getItem(`doppio-${name}`)
    localStorage.setItem(`doppio-${name}`, value)
  } catch { /* A private window keeps nothing. */ }
  return null
}

// What can be set, with what is so until it is: `auto` is as the phone. A pick is an attribute of
// the page, which page.css goes by, and is there before anything is drawn.
const settings = { theme: 'auto', close: 'right' }
const wear = (name, pick) => {
  if (!pick || pick === settings[name]) delete document.documentElement.dataset[name]
  else document.documentElement.dataset[name] = pick
}
for (const name in settings) wear(name, kept(name))

const pause = (ms) => new Promise((then) => setTimeout(then, ms))

// Asks the Karoo, and gives up after [wait]: a Wi-Fi that went away says nothing for minutes.
const reach = async (path, { wait = 5000, ...how } = {}) => {
  const end = new AbortController()
  const late = setTimeout(() => end.abort(), wait)
  try {
    const answer = await fetch(path, { ...how, signal: end.signal })
    return { ok: answer.ok, text: await answer.text() }
  } catch {
    return null
  } finally {
    clearTimeout(late)
  }
}

// A picture that did not come is only its place, without the browser's sign, until it is asked for
// again. This listens before the first one can fail.
let failed = () => {}
let loaded = () => {}
let mended = () => {}
document.addEventListener('error', (e) => {
  if (!e.target.matches?.('img, video')) return
  e.target.classList.add('broken')
  failed(e.target)
}, true)
// A video has no load event: its first data is what counts.
for (const event of ['load', 'loadeddata']) {
  document.addEventListener(event, (e) => {
    if (!e.target.matches?.('img, video')) return
    e.target.classList.remove('broken')
    delete e.target.dataset.tries
    loaded(e.target)
  }, true)
}

addEventListener('DOMContentLoaded', () => {
  const root = document.documentElement
  const view = document.getElementById('view')

  // --- Is the Karoo there? A page in sight asks now and then, and at once when something failed.
  // [away] is 'gone' without an answer, and 'old' when the link is from before the Karoo's app
  // began anew, which only a new code mends.
  const note = document.getElementById('lost')
  let away = null
  let asking = null
  let next = 0
  let over = false
  const plan = () => {
    clearTimeout(next)
    if (over || away === 'old' || document.hidden) return
    next = setTimeout(() => check(), away ? 3000 : 10000)
  }
  const tell = (state) => {
    if (state === away || over) return
    away = state
    clearTimeout(tell.fades)
    note.className = `glass ${state ?? 'back'}`
    note.hidden = false
    root.classList.toggle('lost', away !== null)
    if (away) return
    tell.fades = setTimeout(() => { note.hidden = true }, 2500)
    again()
  }
  const check = () => {
    asking ??= (async () => {
      let state = 'gone'
      for (let n = 0; n < 2 && state === 'gone'; n++) {
        if (n) await pause(1500)
        const answer = await reach('here')
        if (answer) state = answer.ok ? null : 'old'
      }
      tell(state)
      asking = null
      plan()
      return away === null
    })()
    return asking
  }
  // It is back: what did not come is asked for once more, under a new address, as Safari does not
  // load a picture again that failed under the same one.
  const mend = (media) => {
    if (media.tagName === 'VIDEO') {
      media.classList.remove('broken')
      media.load()
    } else if (!media.src.startsWith('data:')) {
      media.src = `${media.src.split('?')[0]}?${Date.now()}`
    }
  }
  // One that did not come though the Karoo is there, as after a gap too short to be noticed, is
  // asked for twice more. True when that is over.
  const isLost = async (media) => {
    if (!await check() || !media.isConnected || !media.classList.contains('broken')) return false
    const tries = Number(media.dataset.tries ?? 0)
    if (tries > 1) return true
    media.dataset.tries = tries + 1
    await pause(600 * (tries + 1))
    if (media.classList.contains('broken')) mend(media)
    return false
  }
  const again = () => {
    for (const img of document.querySelectorAll('img')) {
      if (!img.complete || !img.naturalWidth) mend(img)
    }
    document.querySelectorAll('video.broken').forEach(mend)
    mended()
  }
  // For a press that needs the Karoo: is it known to be gone? Then the note says so once more.
  const isAway = () => {
    if (!away) return false
    note.classList.remove('nudge')
    void note.offsetWidth
    note.classList.add('nudge')
    return true
  }
  if (note) {
    failed = isLost
    document.querySelectorAll('.broken').forEach((media) => failed(media))
    document.addEventListener('visibilitychange', () => document.hidden ? plan() : check())
    addEventListener('pageshow', (e) => { if (e.persisted) check() })
    plan()
  }
  // A saved file and another page are links, and a link to a Karoo that is gone would put the
  // browser's own error in place of the pictures. So it is followed only when there is an answer.
  document.addEventListener('click', async (e) => {
    const link = e.target.closest('a.save, .card a.round, nav a')
    if (!link || !note || e.metaKey || e.ctrlKey) return
    // The finger that held a card comes up as a click too.
    if (root.classList.contains('selecting')) return
    e.preventDefault()
    if (isAway()) return
    const answer = await reach(link.href, { method: 'HEAD' })
    if (!answer?.ok) return await check() && ask(dialog.dataset.gone)
    location.href = link.href
    // Safari stops what still loads as it begins a download, and says nothing about it.
    await pause(1500)
    for (const img of document.querySelectorAll('img')) {
      if (img.complete && !img.naturalWidth) mend(img)
    }
  })

  // Asks [text], and is true for a press on [yes]. Without [yes] it only says so.
  const dialog = document.getElementById('ask')
  const keep = dialog?.querySelector('.no').textContent
  const ask = (text, yes, no = keep) => new Promise((answer) => {
    // An iPhone before iOS 15.4 has no dialogs in a page, only its own.
    if (!dialog.showModal) return answer(yes ? confirm(text) : alert(text))
    const [back, ok] = dialog.querySelectorAll('button')
    dialog.querySelector('p').textContent = text
    back.textContent = no
    back.hidden = !yes
    ok.textContent = yes ?? 'OK'
    let said = false
    back.onclick = () => dialog.close()
    ok.onclick = () => { said = true; dialog.close() }
    dialog.onclick = (e) => {
      const { left, right, top, bottom } = dialog.getBoundingClientRect()
      const { clientX: x, clientY: y, target } = e
      const beside = x < left || x > right || y < top || y > bottom
      if (target === dialog && beside) dialog.close()
    }
    dialog.onclose = () => answer(said)
    dialog.showModal()
  })

  const stop = document.querySelector('form[data-ask]')
  stop?.addEventListener('submit', async (e) => {
    e.preventDefault()
    if (root.classList.contains('busy')) return
    if (away) return ask(stop.dataset.gone)
    if (!await ask(stop.dataset.ask, stop.dataset.yes)) return
    const answer = await reach('stop', { method: 'POST' })
    if (!answer?.ok) {
      check()
      return ask(stop.dataset.gone)
    }
    // The last page comes in place of this one, so a reload does not stop the next link too.
    over = true
    clearTimeout(next)
    const last = new DOMParser().parseFromString(answer.text, 'text/html')
    document.title = last.title
    root.className = ''
    document.body.replaceWith(last.body)
    history.replaceState(null, '', 'shots')
    scrollTo(0, 0)
  })

  const menu = document.querySelector('.settings')
  const picks = [...document.querySelectorAll('[data-pick]')]
  const tick = () => {
    for (const button of picks) {
      const { set, pick } = button.dataset
      button.setAttribute('aria-checked', pick === (root.dataset[set] ?? settings[set]))
    }
  }
  tick()
  for (const button of picks) {
    button.addEventListener('click', () => {
      const { set, pick } = button.dataset
      kept(set, pick)
      wear(set, pick)
      tick()
    })
  }
  document.addEventListener('click', (e) => {
    if (menu && !e.target.closest('.settings')) menu.open = false
  })

  for (const size of document.querySelectorAll('.size')) {
    if (kept('size') === size.id) size.checked = true
    size.addEventListener('change', () => kept('size', size.id))
  }
  if (!view) return

  const track = view.querySelector('.track')
  const main = document.querySelector('main')
  let cards = [...document.querySelectorAll('.card')]
  const still = matchMedia('(prefers-reduced-motion: reduce)')
  let slides = []
  let now = -1
  let from = null

  // An iPhone shares a picture only when it is in the page itself; one with an address, as the
  // address. Without the link it stays as it is.
  const inside = async (img) => {
    if (img.src.startsWith('data:')) return
    try {
      const answer = await fetch(img.src)
      if (!answer.ok) return
      const file = await answer.blob()
      const reader = new FileReader()
      reader.onload = () => { img.src = reader.result }
      reader.readAsDataURL(file)
    } catch { /* The link is closed. */ }
  }

  // Each card's picture on a slide of its own. They load as they come near, a video when it is up.
  const lay = () => {
    const given = slides.length ? null : track.querySelector('.slide > *')
    slides = cards.map((card) => {
      const slide = document.createElement('div')
      slide.className = 'slide'
      if (given && card.dataset.id === view.dataset.id) {
        slide.append(given)
        return slide
      }
      const media = document.createElement(card.dataset.long ? 'video' : 'img')
      const at = `shots/${card.dataset.id}`
      if (card.dataset.long) {
        Object.assign(media, { controls: true, playsInline: true, muted: true, preload: 'none' })
        media.poster = `${at}/still`
      } else {
        media.loading = 'lazy'
        media.src = `${at}/file`
        media.alt = card.dataset.when
      }
      slide.append(media)
      return slide
    })
    track.replaceChildren(...slides)
  }

  // What stands round the slide [i]: which one it is, its time, its button and the ways on.
  const turned = (i) => {
    if (i === now || !cards[i]) return
    const old = slides[now]?.firstChild
    if (old?.pause) old.pause()
    now = i
    const { id, when, place, long } = cards[i].dataset
    const media = slides[i].firstChild
    if (!long) inside(media)
    else if (!media.src || media.error) {
      media.classList.remove('broken')
      media.src = `shots/${id}/file`
    }
    if (long) media.play().catch(() => {})
    view.querySelector('.place').textContent = cards.length > 1 ? place : ''
    view.querySelector('.when').textContent = media.dataset.gone ?? when
    view.querySelector('.save').href = `shots/${id}/save`
    for (const [name, to] of [['left', cards[i - 1]], ['right', cards[i + 1]]]) {
      const side = view.querySelector(`.side.${name}`)
      side.hidden = !to
      if (to) side.href = `shots/${to.dataset.id}`
    }
    if (history.state?.shot !== id) {
      history.replaceState({ ...history.state, shot: id }, '', `shots/${id}`)
    }
  }

  const go = (i, smooth) => {
    if (!cards[i]) return
    const behavior = smooth && !still.matches ? 'smooth' : 'instant'
    track.scrollTo({ left: i * track.clientWidth, behavior })
    if (behavior === 'instant') turned(i)
  }

  const show = (id) => {
    const i = cards.findIndex((c) => c.dataset.id === id)
    if (i < 0) return
    lay()
    root.classList.add('showing')
    now = -1
    go(i, false)
    view.focus({ preventScroll: true })
  }

  const hide = () => {
    root.classList.remove('showing')
    track.replaceChildren()
    now = -1
    from?.focus({ preventScroll: true })
  }

  // A large one that does not come at all was deleted in between, if the Karoo says so.
  const says = (media) => {
    const i = slides.indexOf(media.closest('.slide'))
    if (i < 0 || i !== now || !cards[i]) return
    view.querySelector('.when').textContent = media.dataset.gone ?? cards[i].dataset.when
  }
  failed = async (media) => {
    if (!await isLost(media)) return
    const { id } = cards[slides.indexOf(media.closest('.slide'))]?.dataset ?? {}
    const answer = id && await reach(`shots/${id}/file`, { method: 'HEAD' })
    if (!answer || answer.ok) return
    media.dataset.gone = view.dataset.gone
    says(media)
  }
  loaded = (media) => {
    delete media.dataset.gone
    says(media)
  }

  // The Karoo is back: the open picture goes into the page, or an iPhone would share its address.
  mended = () => {
    // While some are being deleted there may be none at this place.
    if (cards[now] && !cards[now].dataset.long) inside(slides[now].firstChild)
  }

  const close = () => {
    if (history.state?.over) return history.back()
    hide()
    history.replaceState(null, '', 'shots')
  }

  // --- Picking. A card that is held is the first; then a tap picks or drops one.
  const title = document.querySelector('h1')
  const name = title.textContent
  const isPicked = (card) => card.getAttribute('aria-selected') === 'true'
  const picking = () => root.classList.contains('selecting')
  const count = () => {
    const n = cards.filter(isPicked).length
    title.textContent = picking() ? main.dataset.picked.replace('{0}', n) : name
    main.querySelector('.picked .delete').disabled = n === 0
  }
  const pick = (card, on = !isPicked(card)) => { card.setAttribute('aria-selected', on); count() }
  const begin = (card) => {
    root.classList.add('selecting')
    if (menu) menu.open = false
    if (card) pick(card, true)
    count()
  }
  const end = () => {
    root.classList.remove('selecting')
    for (const card of cards) card.removeAttribute('aria-selected')
    count()
  }

  let hold = null
  let held = false
  const release = () => { clearTimeout(hold); hold = null }
  main.addEventListener('pointerdown', (e) => {
    const card = e.target.closest('.card')
    held = false
    if (!card || picking() || e.button !== 0) return
    const { clientX: x, clientY: y } = e
    hold = setTimeout(() => { held = true; navigator.vibrate?.(12); begin(card) }, 420)
    main.onpointermove = (m) => { if (Math.hypot(m.clientX - x, m.clientY - y) > 10) release() }
  })
  for (const over of ['pointerup', 'pointercancel']) {
    addEventListener(over, () => { release(); setTimeout(() => { held = false }, 350) })
  }
  addEventListener('scroll', release, { passive: true })
  // A mouse's other button does the same, and a phone's own menu would only offer the link.
  main.addEventListener('contextmenu', (e) => {
    const card = e.target.closest('.card')
    if (!card) return
    e.preventDefault()
    release()
    if (!picking()) begin(card)
  })

  // Deletes them on the Karoo, one after the other, and takes each that is gone off the page. When
  // one fails the rest stays as it is, picked too, so that a second press goes on from there.
  let busy = false
  const remove = async (gone) => {
    if (busy || !gone.length || isAway()) return
    const { ask: one, askMany, keepMany, yes } = main.dataset
    const text = gone.length === 1 ? one : askMany.replace('{0}', gone.length)
    if (!await ask(text, yes, gone.length === 1 ? keep : keepMany)) return
    busy = true
    root.classList.add('busy')
    const shown = now
    let done = 0
    for (const card of gone) {
      const answer = await reach(`shots/${card.dataset.id}/delete`, { method: 'POST', wait: 8000 })
      if (!answer?.ok) break
      done++
      const used = document.querySelector('.storage')
      if (used) used.innerHTML = answer.text
      card.remove()
      cards = cards.filter((c) => c !== card)
      const [at, all] = card.dataset.place.split(' / ').map(Number)
      for (const { dataset } of cards) {
        const place = Number(dataset.place.split(' / ')[0])
        dataset.place = `${place > at ? place - 1 : place} / ${all - 1}`
      }
    }
    busy = false
    root.classList.remove('busy')
    if (!cards.length) return location.replace('shots')
    const large = root.classList.contains('showing')
    if (done && large && shown >= 0) show(cards[Math.min(shown, cards.length - 1)].dataset.id)
    if (done === gone.length) return picking() && end()
    count()
    if (await check()) ask(dialog.dataset.failed)
  }

  main.querySelector('.picked .delete')?.addEventListener('click', () => {
    remove(cards.filter(isPicked))
  })
  main.querySelector('.picked .done')?.addEventListener('click', end)
  main.querySelector('.picked .all')?.addEventListener('click', () => {
    const on = !cards.every(isPicked)
    for (const card of cards) pick(card, on)
  })
  menu?.querySelector('.pick')?.addEventListener('click', () => begin())
  view.querySelector('.delete').addEventListener('click', () => remove([cards[now]]))

  track.addEventListener('scroll', () => {
    if (now >= 0) turned(Math.round(track.scrollLeft / track.clientWidth))
  }, { passive: true })
  addEventListener('resize', () => { if (now >= 0) go(now, false) })

  document.addEventListener('click', (e) => {
    if (e.metaKey || e.ctrlKey) return
    const card = e.target.closest('.card')
    if (card && (held || picking())) {
      // The finger that held it comes up as a click too.
      e.preventDefault()
      if (!held) pick(card)
      held = false
      return
    }
    const link = e.target.closest('.shot')
    const side = e.target.closest('.side')
    if (link) {
      e.preventDefault()
      from = link
      const { id } = link.closest('.card').dataset
      history.pushState({ over: true, shot: id }, '', `shots/${id}`)
      show(id)
    } else if (side) {
      e.preventDefault()
      go(now + (side.classList.contains('left') ? -1 : 1), true)
    } else if (e.target.closest('.view .close') || e.target.matches('.view, .track, .slide')) {
      e.preventDefault()
      close()
    }
  })
  document.addEventListener('keydown', (e) => {
    if (dialog.open) return
    if (e.key === 'Escape' && menu?.open) menu.open = false
    else if (e.key === 'Escape' && picking()) end()
    if (!root.classList.contains('showing')) return
    if (e.key === 'Escape') close()
    if (e.key === 'ArrowLeft') go(now - 1, true)
    if (e.key === 'ArrowRight') go(now + 1, true)
  })
  addEventListener('popstate', () => {
    if (!over) history.state?.shot ? show(history.state.shot) : hide()
  })

  // Opened by the link of one: the others go beside it.
  if (view.dataset.id) show(view.dataset.id)
})
