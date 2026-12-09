'use strict'

const byId = id => document.getElementById(id)
const node = (tag, value, className) => {
  const element = document.createElement(tag)
  element.textContent = value
  if (className) element.className = className
  return element
}
const themeButton = byId('theme')
function setTheme(dark) {
  document.documentElement.dataset.theme = dark ? 'dark' : 'light'
  themeButton.textContent = dark ? 'Светлая тема' : 'Тёмная тема'
}
let savedTheme
try { savedTheme = localStorage.getItem('site-theme') } catch { /* private browsing */ }
setTheme(['dark', 'v2'].includes(savedTheme))
themeButton.onclick = () => {
  setTheme(document.documentElement.dataset.theme !== 'dark')
  try { localStorage.setItem('site-theme', document.documentElement.dataset.theme) } catch { /* session only */ }
}

let tickets = []
let active = 0
let helperTicket
let selectedQuestion = 0
let request
const helper = byId('helper')

const conversations = new Map()
function conversation() {
  const key = helperTicket + '-' + selectedQuestion
  if (!conversations.has(key)) conversations.set(key, [])
  return conversations.get(key)
}
function drawThread() {
  byId('thread').replaceChildren(...conversation().map(line => node('p', line, 'bubble')))
}
function openHelper(index, ticketIndex = active) {
  helperTicket = ticketIndex
  selectedQuestion = index
  byId('context').textContent = 'Билет ' + (helperTicket + 1) + ' · ' + tickets[helperTicket][index].title
  byId('message').value = index === 2 ? 'Подскажи первый шаг решения.' : 'Объясни тему простыми словами и задай мне вопрос для самопроверки.'
  byId('reply').textContent = ''
  drawThread()
  helper.showModal()
}
helper.addEventListener('close', () => request?.abort())
byId('ask').onsubmit = async event => {
  event.preventDefault()
  const message = byId('message').value.trim()
  if (!message) return
  const history = conversation()
  request?.abort()
  const controller = new AbortController()
  request = controller
  byId('send').disabled = true
  byId('reply').textContent = 'DeepSeek готовит ответ…'
  try {
    const response = await fetch('./tutor.php', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ ticket: helperTicket + 1, question: selectedQuestion + 1, message, history: history.slice(-4).map(line => Array.from(line).slice(0, 400).join('')) }),
      signal: controller.signal
    })
    if (!response.headers.get('content-type')?.includes('application/json')) throw new Error()
    const data = await response.json()
    if (controller.signal.aborted) return
    if (response.ok && data.answer) {
      history.push('Ты · ' + message, 'DeepSeek · ' + data.answer)
      drawThread()
      byId('reply').textContent = ''
      byId('message').value = ''
    } else byId('reply').textContent = data.error || 'Помощник временно недоступен.'
  } catch {
    if (!controller.signal.aborted) byId('reply').textContent = 'Не удалось связаться с помощником. Проверь соединение и попробуй ещё раз.'
  } finally {
    if (request === controller) byId('send').disabled = false
  }
}

function renderIndex() {
  const term = byId('search').value.trim().toLocaleLowerCase('ru')
  const links = []
  tickets.forEach((ticket, index) => {
    const number = index + 1
    const searchable = ticket.map(q => q.title + ' ' + q.question).join(' ').toLocaleLowerCase('ru')
    if (term && !(String(number) === term || (!/^\d+$/.test(term) && searchable.includes(term)))) return
    const link = node('a', String(number).padStart(2, '0'))
    link.href = '#ticket-' + number
    link.setAttribute('aria-label', 'Билет ' + number + '. ' + ticket[0].title)
    if (index === active) link.setAttribute('aria-current', 'page')
    link.onclick = () => { if (index === active) byId('ticket').focus() }
    links.push(link)
  })
  byId('tickets').replaceChildren(...links)
  byId('empty').hidden = links.length !== 0
}

function showTicket(focus = false) {
  const number = Number(/^#ticket-(\d+)$/.exec(location.hash)?.[1])
  active = number >= 1 && number <= tickets.length ? number - 1 : 0
  if (helper.open) helper.close()
  byId('ticket').textContent = 'Билет ' + String(active + 1).padStart(2, '0')
  const articles = tickets[active].map((question, index) => {
    const article = node('article', '')
    article.append(node('div', ['01 / Теория', '02 / Теория', '03 / Задача'][index], 'meta'),
      node('h3', question.title), node('p', question.question))
    const details = node('details', '')
    details.append(node('summary', index === 2 ? 'Посмотреть решение' : 'Открыть конспект'), node('p', question.answer))
    const ask = node('button', 'Спросить DeepSeek ↗', 'ask-link')
    ask.onclick = () => openHelper(index)
    const actions = node('div', '', 'actions')
    actions.append(details, ask)
    article.append(actions)
    return article
  })
  byId('questions').replaceChildren(...articles)
  renderIndex()
  renderTicketTools()
  if (focus) byId('ticket').focus()
}

async function start() {
  try {
    const response = await fetch('./tickets.json')
    if (!response.ok) throw new Error()
    tickets = await response.json()
    showTicket()
    initStudio()
    window.addEventListener('hashchange', () => { if (location.hash.startsWith('#ticket-')) { selectMode('Билеты'); showTicket(true) } })
    byId('search').oninput = renderIndex
    byId('random').disabled = false
    byId('random').onclick = () => {
      byId('search').value = ''
      selectMode('Билеты')
      location.hash = 'ticket-' + ((active + 1 + Math.floor(Math.random() * (tickets.length - 1))) % tickets.length + 1)
    }
  } catch {
    byId('ticket').textContent = 'Не удалось загрузить билеты'
    const retry = node('button', 'Попробовать снова')
    retry.onclick = start
    byId('questions').replaceChildren(retry)
  }
}
start()

