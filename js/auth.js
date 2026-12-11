import { loadData, saveData, uid } from './store.js';
import { $, $$ } from './app.js';

const encoder=new TextEncoder();
const hex=(buffer)=>[...new Uint8Array(buffer)].map(b=>b.toString(16).padStart(2,'0')).join('');
async function hash(password,salt){return hex(await crypto.subtle.digest('SHA-256',encoder.encode(`${salt}:${password}`)))}
function salt(){const bytes=crypto.getRandomValues(new Uint8Array(16));return hex(bytes)}
function validPassword(p){return p.length>=8&&/[A-Za-z]/.test(p)&&/\d/.test(p)}
function error(name,message){const el=$(`[data-error="${name}"]`);if(el)el.textContent=message}
function clearErrors(){$$('.error').forEach(el=>el.textContent='')}
function togglePasswords(){$$('[data-toggle-password]').forEach(btn=>btn.onclick=()=>{const input=$(btn.dataset.togglePassword);input.type=input.type==='password'?'text':'password';btn.textContent=input.type==='password'?'Show':'Hide'})}

export function initSignup(){
  togglePasswords();const form=$('#signup-form'),password=$('#password'),meter=$('.strength span');
  password.oninput=()=>{let score=Math.min(4,[password.value.length>=8,/[A-Z]/.test(password.value),/\d/.test(password.value),/[^A-Za-z0-9]/.test(password.value)].filter(Boolean).length);meter.style.width=`${score*25}%`;meter.style.background=score>2?'#4f8b61':'#f25f4b'};
  form.onsubmit=async e=>{e.preventDefault();clearErrors();const values=Object.fromEntries(new FormData(form));values.email=values.email.trim();let ok=true;
    if(!values.name.trim()){error('name','Tell us what to call you.');ok=false}
    if(!values.email.toLowerCase().endsWith('@g.msuiit.edu.ph')){error('email',"Hmm, that email isn't from our campus.");ok=false}
    if(!validPassword(values.password)){error('password','Use 8+ characters with a letter and number.');ok=false}
    if(values.password!==values.confirm){error('confirm','Those passwords are not twins yet.');ok=false}
    const data=loadData();if(data.users.some(u=>u.email===values.email.toLowerCase())){error('email','That account is already in the hunt.');ok=false}
    if(!ok)return;const s=salt(),user={id:uid('user'),name:values.name.trim(),email:values.email.toLowerCase(),salt:s,hash:await hash(values.password,s),joined:new Date().toISOString()};
    data.users.push(user);if(!saveData(data))return error('email','Could not save your account.');enterBoard(user.id);
  };
}
export function initSignin(){
  togglePasswords();const form=$('#signin-form'),button=$('button[type=submit]',form);
  let lockUntil=Number(localStorage.getItem('iitrack.lockUntil')||0),timer;
  function lockTick(){const left=Math.ceil((lockUntil-Date.now())/1000);if(left>0){button.disabled=true;button.textContent=`Try again in ${left}s`;timer=setTimeout(lockTick,500)}else{button.disabled=false;button.textContent='Follow the Clue';clearTimeout(timer)}}lockTick();
  form.onsubmit=async e=>{e.preventDefault();clearErrors();if(Date.now()<lockUntil)return;const values=Object.fromEntries(new FormData(form)),data=loadData(),user=data.users.find(u=>u.email===values.email.trim().toLowerCase());let correct=false;
    if(user)correct=user.hash==='demo'?values.password==='demo1234':await hash(values.password,user.salt)===user.hash;
    if(!correct){let attempts=Number(localStorage.getItem('iitrack.failed')||0)+1;localStorage.setItem('iitrack.failed',attempts);error('form',`No match. ${Math.max(0,5-attempts)} tries before a short cooldown.`);
      if(attempts>=5){lockUntil=Date.now()+30000;localStorage.setItem('iitrack.lockUntil',lockUntil);localStorage.setItem('iitrack.failed','0');lockTick()}return}
    localStorage.removeItem('iitrack.failed');enterBoard(user.id);
  };
}
function enterBoard(userId){
  localStorage.removeItem('iitrack.pending');
  localStorage.setItem('iitrack.session',JSON.stringify({userId,expires:Date.now()+86400000}));
  location.href='home.html';
}
