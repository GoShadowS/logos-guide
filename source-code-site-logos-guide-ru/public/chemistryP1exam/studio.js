'use strict'
const modes = ['Билеты','Тесты','Зачёт','Карточки','Задачи','Лаборатория','Ошибки','Избранное','Тетрадь','Прогресс','Чат']
const fresh = {stars:[], learned:[], mistakes:[], notes:{}, log:[], quiz:null, exam:null, again:[]}
let state
try { state = {...fresh, ...JSON.parse(localStorage.getItem('logos-chem-v2'))} } catch { state = fresh }
function save() { try { localStorage.setItem('logos-chem-v2', JSON.stringify(state)) } catch { /* current session stays usable */ } }
const panel = () => byId('workspace')
function button(text, fn, primary=false) {
  const b = node('button', text, primary ? 'primary' : '')
  b.type = 'button'
  b.onclick = fn
  return b
}
function picker(items, selected, change, label) {
  const el = document.createElement('select')
  el.setAttribute('aria-label', label)
  items.forEach((v,i) => el.add(new Option(v,i)))
  el.selectedIndex = selected
  el.onchange = () => change(el.selectedIndex)
  return el
}
function box(...children) { const el=node('div','','block'); el.append(...children);return el }
function disclosure(title, body) {
  const d=node('details','');d.append(node('summary',title),node('p',body));return d
}
function shuffled(values) {
  const arr=[...values]
  for(let i=arr.length-1;i>0;i--) { const j=Math.floor(Math.random()*(i+1));[arr[i],arr[j]]=[arr[j],arr[i]] }
  return arr
}
function toggle(list,id) {
  const i=list.indexOf(id)
  if(i<0) list.push(id)
  else list.splice(i,1)
  save()
}
const number = i => String(i+1).padStart(2,'0')
function goTicket(i) { selectMode('Билеты');location.hash='ticket-'+(i+1);showTicket(true);byId('sheet').scrollIntoView() }
function renderTicketTools() {
  byId('ticketTools').replaceChildren(
    button(state.stars.includes(active)?'★ В избранном':'☆ В избранное',()=>{toggle(state.stars,active);renderTicketTools()}),
    button(state.learned.includes(active)?'✓ Изучен':'Отметить изученным',()=>{toggle(state.learned,active);renderTicketTools()}))
}
let clock, mode
function initStudio() {
  byId('modes').replaceChildren(...modes.map(name=>button(name,()=>selectMode(name))))
  selectMode('Билеты')
}
function selectMode(name) {
  clearInterval(clock)
  mode=name
  for(const b of byId('modes').children)b.setAttribute('aria-pressed',String(b.textContent===name))
  document.querySelector('.desk').hidden=name!=='Билеты'
  panel().hidden=name==='Билеты'
  panel().replaceChildren(node('h2',name))
  if(name==='Билеты')return
  const views={'Тесты':quiz,'Зачёт':exam,'Карточки':cards,'Задачи':tasks,'Лаборатория':lab,'Ошибки':errors,'Избранное':favorites,'Тетрадь':notes,'Прогресс':progress,'Чат':chat}
  views[name]()
}
function startQuiz(ids) {
  state.quiz={ids:shuffled(ids), at:0, hits:0, choice:null};save();selectMode('Тесты')
}
function quiz() {
  const q=state.quiz
  if(!q) {
    panel().append(node('p','Выбери длину теста. После каждого ответа можно открыть объяснение.'),...[[5,'Блиц · 5 вопросов'],[10,'Тренировка · 10'],[17,'Все 17 вопросов']].map(([n,label])=>button(label,()=>startQuiz(shuffled(quizBank.keys()).slice(0,n)),n===5)))
    return
  }
  const id=q.ids[q.at],row=quizBank[id],answered=q.choice!==null
  panel().append(node('small','Вопрос '+(q.at+1)+' из '+q.ids.length+' · Верно '+q.hits),node('h3',row[0]))
  const options=answered?[1,2,3]:shuffled([1,2,3])
  for(const k of options){
    const b=button(row[k],()=>{
      if(q.choice!==null)return
      q.choice=k
      if(k===1){q.hits++;state.mistakes=state.mistakes.filter(x=>x!==id)}
      else if(!state.mistakes.includes(id))state.mistakes.push(id)
      save();selectMode('Тесты')
    })
    b.disabled=answered;panel().append(b)
  }
  if(answered)panel().append(box(node('strong',q.choice===1?'Верно':'Правильный ответ — '+row[1]),node('p',tickets[id][row[4]].answer),button(q.at+1===q.ids.length?'Итоги теста':'Следующий вопрос',()=>{
    q.at++;q.choice=null
    if(q.at===q.ids.length){state.log.push({kind:'Тест',label:q.hits+' / '+q.ids.length,date:Date.now()});state.quiz=null;save();selectMode('Прогресс')}
    else {save();selectMode('Тесты')}
  },true)))
}
function errors() {
  if(!state.mistakes.length){panel().append(node('p','Здесь появятся вопросы, в которых ты ошибся на тесте.'));return}
  panel().append(button('Пройти тест по ошибкам',()=>startQuiz(state.mistakes),true))
  for(const id of state.mistakes)panel().append(box(node('h3',quizBank[id][0]),disclosure('Разобрать ответ',tickets[id][quizBank[id][4]].answer)))
}
function favorites() {
  if(!state.stars.length)panel().append(node('p','Нажми «В избранное» в билете, чтобы быстро вернуться к нему.'))
  for(const i of state.stars)panel().append(button('Билет '+number(i)+' · '+tickets[i][0].title,()=>goTicket(i)))
}
let examMinutes=15
function finishExam() {state.exam.review=true;save();selectMode('Зачёт')}
function exam() {
  const e=state.exam
  if(!e){panel().append(node('p','Вытяни билет, запиши два теоретических ответа и решение задачи. После сдачи сравни их с разборами.'),picker(['10 минут','15 минут','20 минут'],[10,15,20].indexOf(examMinutes),i=>examMinutes=[10,15,20][i],'Время подготовки'),button('Вытянуть билет',()=>{
    state.exam={id:Math.floor(Math.random()*tickets.length),end:Date.now()+examMinutes*60000,answers:['','',''],grades:[null,null,null],review:false};save();selectMode('Зачёт')
  },true));return}
  if(!e.review && Date.now()>=e.end){finishExam();return}
  const timer=node('span','','timer')
  panel().append(node('h3','Билет '+number(e.id)),timer)
  if(!e.review){
    const tick=()=>{const left=Math.ceil((e.end-Date.now())/1000);if(left<=0){finishExam();return}timer.textContent='Осталось '+Math.floor(left/60)+':'+String(left%60).padStart(2,'0')}
    tick();clock=setInterval(tick,500)
  } else timer.textContent='Самопроверка · оцени каждый ответ'
  const finish=button('Сохранить результат',()=>{
    const sum=e.grades.reduce((a,b)=>a+b,0)
    state.log.push({kind:'Зачёт · билет '+number(e.id),label:'Самооценка '+sum+' / 6',date:Date.now()});state.exam=null;save();selectMode('Прогресс')
  },true)
  finish.disabled=e.grades.includes(null)
  tickets[e.id].forEach((item,i)=>{
    const section=box(node('h3',item.title),node('p',item.question))
    if(!e.review){const a=node('textarea','');a.value=e.answers[i];a.placeholder='Твой ответ';a.setAttribute('aria-label',item.title);a.oninput=()=>{e.answers[i]=a.value;save()};section.append(a)}
    else section.append(node('p','Твой ответ: '+(e.answers[i]||'Пропущено')),node('p',item.answer),picker(['Выбери оценку','0 · пока не знаю','1 · частично','2 · полностью'],e.grades[i]===null?0:e.grades[i]+1,value=>{e.grades[i]=value?value-1:null;save();finish.disabled=e.grades.includes(null)},'Самооценка ответа '+(i+1)))
    panel().append(section)
  })
  panel().append(e.review?finish:button('Сдать досрочно',finishExam,true))
}
let deck=[],cardType=0
function deal(){const ids=tickets.flatMap((t,i)=>t.map((_,k)=>i*3+k));deck=shuffled(cardType===2?state.again:ids.filter(n=>cardType===1?n%3===2:n%3!==2))}
function cards(){
  panel().append(picker(['Теория','Задачи','Отложенные карточки'],cardType,i=>{cardType=i;deal();selectMode(mode)},'Колода'))
  if(!deck.length){panel().append(button('Начать повторение',()=>{deal();if(deck.length)selectMode(mode);else panel().lastChild.textContent='Отложенных карточек нет'}));return}
  const id=deck[0],item=tickets[Math.floor(id/3)][id%3]
  const section=box(node('small','Осталось '+deck.length),node('h3',item.title),node('p',item.question))
  const reveal=button('Показать ответ',()=>{
    reveal.remove()
    function advance(repeat){state.again=state.again.filter(x=>x!==id);if(repeat)state.again.push(id);deck.shift();save();selectMode(mode)}
    section.append(node('p',item.answer),button('Повторить позже',()=>advance(true)),button('Помню',()=>advance(false),true))
  })
  section.append(reveal);panel().append(section)
}
let taskIndex=0, exercise=null
function newExercise() {
  const scale=1+Math.floor(Math.random()*16)
  const percent=2+Math.floor(Math.random()*23)
  const total=scale*100,solute=scale*percent
  const variants=[
    ['В '+total+' г раствора содержится '+solute+' г соли. Найди массовую долю соли в процентах.',percent,'ω = m соли / m раствора × 100 %'],
    ['Сколько граммов соли потребуется для '+total+' г '+percent+'%-ного раствора?',solute,'m соли = m раствора × ω / 100 %'],
    ['Сколько граммов воды нужно для приготовления '+total+' г '+percent+'%-ного раствора соли?',total-solute,'m воды = m раствора − m соли']
  ]
  exercise=shuffled(variants)[0];selectMode('Задачи')
}
function practiceTask() {
  const area=box(node('h3','Расчёты растворов'),button('Новый пример',newExercise))
  if(!exercise)return area
  const [prompt,key,hint]=exercise
  const field=node('input','');field.inputMode='decimal';field.setAttribute('aria-label','Числовой ответ')
  const result=node('output','');result.setAttribute('aria-live','polite')
  area.append(node('p',prompt),field,button('Проверить число',()=>{
    const raw=field.value.trim().replace(',','.')
    result.textContent=raw && Number(raw)===key?'Верно!':raw?'Попробуй ещё раз. Сверь единицы с условием.':'Введи число.'
  }),result,disclosure('Подсказка',hint))
  return area
}
function tasks(){
  const item=tickets[taskIndex][2]
  panel().append(picker(tickets.map((t,i)=>number(i)+' · '+t[2].title),taskIndex,i=>{taskIndex=i;selectMode(mode)},'Задача'),box(node('p',item.question),disclosure('Проверить ход решения',item.answer)),button('Обсудить задачу',()=>{openHelper(2,taskIndex)}),practiceTask())
}
let calcIndex=0
const calculators=[
 ['Количество вещества','n = m / M','Масса, г','Молярная масса, г/моль','моль',(a,b)=>a/b],
 ['Массовая доля','ω = m вещества / m раствора × 100 %','Масса вещества, г','Масса раствора, г','%',(a,b)=>100*a/b],
 ['Молярная концентрация','c = n / V','Количество вещества, моль','Объём раствора, л','моль/л',(a,b)=>a/b],
 ['Масса по количеству вещества','m = n × M','Количество вещества, моль','Молярная масса, г/моль','г',(a,b)=>a*b]
]
function lab(){
  const [title,formula,l1,l2,unit,compute]=calculators[calcIndex]
  panel().append(picker(calculators.map(r=>r[0]),calcIndex,i=>{calcIndex=i;selectMode(mode)},'Тип расчёта'))
  const form=node('form',''),inputs=[l1,l2].map(label=>{const el=node('input','');el.inputMode='decimal';const field=node('label',label);field.append(el);form.append(field);return el})
  const result=node('output','');result.setAttribute('aria-live','polite')
  form.append(node('button','Рассчитать','primary'),result)
  form.onsubmit=e=>{e.preventDefault();const [a,b]=inputs.map(el=>el.value.trim()?Number(el.value.trim().replace(',','.')):NaN)
    result.textContent=Number.isFinite(a)&&Number.isFinite(b)&&a>=0&&b>0&&(calcIndex!==1||a<=b)?compute(a,b).toLocaleString('ru',{maximumSignificantDigits:8})+' '+unit:'Проверь значения и единицы измерения.'}
  panel().append(box(node('h3',title),node('p',formula),form))
}
let noteIndex=0
function notes(){
  const a=node('textarea','');a.rows=7;a.value=state.notes[noteIndex]||'';a.setAttribute('aria-label','Заметка к билету')
  const status=node('small','Заметки сохраняются в этом браузере.')
  a.oninput=()=>{state.notes[noteIndex]=a.value;save();status.textContent='Записано для билета '+number(noteIndex)}
  panel().append(picker(tickets.map((t,i)=>'Билет '+number(i)+' · '+t[0].title),noteIndex,i=>{noteIndex=i;selectMode(mode)},'Билет для заметки'),a,status,button('Открыть билет',()=>goTicket(noteIndex)))
}
function progress(){
  const meter=node('progress','');meter.max=tickets.length;meter.value=state.learned.length
  panel().append(node('h3','Изучено '+state.learned.length+' из '+tickets.length+' билетов'),meter,button('Продолжить подготовку',()=>{const i=tickets.findIndex((_,i)=>!state.learned.includes(i));goTicket(i<0?0:i)}),node('h3','История попыток'))
  if(!state.log.length)panel().append(node('p','Заверши тест или зачёт, чтобы увидеть результат.'))
  for(const entry of [...state.log].reverse()) panel().append(box(node('small',new Date(entry.date).toLocaleString('ru')),node('strong',entry.kind+' · '+entry.label)))
}
let chatTicket=0,chatQuestion=0
function chat(){
  panel().append(node('p','Выбери задание для диалога с преподавателем DeepSeek.'),picker(tickets.map((t,i)=>'Билет '+number(i)),chatTicket,i=>{chatTicket=i;chatQuestion=0;selectMode(mode)},'Билет чата'),picker(tickets[chatTicket].map(q=>q.title),chatQuestion,i=>chatQuestion=i,'Тема чата'),button('Открыть диалог',()=>{openHelper(chatQuestion,chatTicket)},true))
}
