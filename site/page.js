(d=>{
const $=s=>d.querySelector(s),all=s=>[...d.querySelectorAll(s)],lang=$('.lang')
// Each download moves to the instructions of its system; a link to a system opens them too.
const open=()=>{const s=location.hash&&$('.row'+location.hash+' details');if(s)s.open=true}
addEventListener('hashchange',open);open()
all('#get,.row .dl').forEach(l=>l.addEventListener('click',()=>{const r=all('.row').find(r=>[...r.querySelectorAll('.dl')].some(x=>x.href==l.href));if(r)location.hash=r.id}))
d.addEventListener('click',e=>{if(!lang.contains(e.target))lang.open=false})
d.addEventListener('keydown',e=>{if(e.key=='Escape'&&lang.open){lang.open=false;lang.firstChild.focus()}})
})(document)
