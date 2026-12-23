const {JSDOM}=require('jsdom');
const {readFileSync}=require('node:fs');
const {join}=require('node:path');
const assert=require('node:assert/strict');
const dom=new JSDOM('<!doctype html><body><iframe id="aid-auth-widget-iFrame"></iframe></body>',{url:'https://idmsa.apple.com/',runScripts:'outside-only',pretendToBeVisual:true});
try {
 const w=dom.window;
 const frame=w.document.querySelector('iframe'), d=frame.contentDocument;
 d.body.innerHTML='<input type="email"><button>OK</button>';
 const size={left:240,top:242,width:480,height:56};
 function prepare(e){
  e.getClientRects=()=>[size];e.getBoundingClientRect=()=>size;e.scrollIntoView=()=>{};
  Object.defineProperty(e,'value',{get(){throw new Error('Value must not be accessed')}});
 }
 const button=d.querySelector('button'), input=d.querySelector('input');
 prepare(button);prepare(input);
 let submitted=0;
 button.addEventListener('click',()=>submitted++);
 w.__amtvLang='pl';
 w.eval(readFileSync(join(__dirname,'..','amtv','res','raw','signin.js'),'utf8'));
 const remote=w.__amtvSignin;
 assert(w.document.querySelector('#amtv-signin-hint').textContent.includes('wybierz'));
 assert(input.classList.contains('amtv-focus'));
 assert.equal(remote.key('ok'),'tap:360,270');
 remote.key('down');
 assert(button.classList.contains('amtv-focus'));
 remote.key('ok');
 assert.equal(submitted,1);
 const second=d.createElement('input');second.type='password';prepare(second);d.body.append(second);
 assert.equal(remote.key('ok'),'tap:360,270');
 assert(second.classList.contains('amtv-focus'));
 console.log('Mock Apple form, focus, OK & keyboard tap coordinates: OK. No real account data.');
} finally { dom.window.close() }
