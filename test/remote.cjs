const {JSDOM}=require('jsdom');
const {readFileSync}=require('node:fs');
const {join}=require('node:path');
const assert=require('node:assert/strict');
const tick=(delay=10)=>new Promise(resolve=>setTimeout(resolve,delay));
async function main(){
 const dom = new JSDOM('<!DOCTYPE html><html><head></head><body></body></html>',{url:'https://music.apple.com/pl/search',runScripts:'outside-only',pretendToBeVisual:true});
 const w=dom.window;
 w.Element.prototype.animate=()=>({pause(){},play(){},cancel(){}});
 try {
 Object.defineProperty(w.navigator,'language',{value:'pl-PL'});
 const calls=[], messages=[];
 let loginCalls=0, keyboardCalls=0, slideCalls=0;
 const playback=[];
 const mk = Object.assign(new w.EventTarget(),{
   isAuthorized:false, storefrontId:'pl', playbackState:0,
   authorize:async()=>{loginCalls++;throw new Error('test cancel')},
   pause(){}, play(){}, skipToNextItem(){}, skipToPreviousItem(){},
   api:{music: async (path)=>{calls.push(path);return {data:{data:[]}}}}
 });
 w.MusicKit={getInstance:()=>mk};
 w.AmtvNative={mode(){},lang(){},ready(){},playing(...state){playback.push(state)},startSlideshow(){slideCalls++},status(){},keyboard(){keyboardCalls++},capability:msg=>messages.push(msg)};
 w.fetch=async (url,options)=>{
   assert.equal(url.origin,'https://amp-api.music.apple.com');assert.equal(options.redirect,'error');
   return {ok:true,status:200,json:async()=>({data:[{id:'pl'}]})};
 };
 for(const name of ['page','brand','tv_i18n','tv_core','tv_screens','tv_player']){
   w.eval(readFileSync(join(__dirname,'..','amtv','res','raw',name+'.js'),'utf8'));
 }
 const T=w.__tv;
 const dict=w.__amtvI18n;
 assert.deepEqual(Object.keys(dict.pl).sort(),Object.keys(dict.en).sort());
 console.log('PL', Object.keys(dict.pl).length);
 const p=T.boot();
 await tick();
 mk.dispatchEvent(new w.Event('authReflectionDidComplete'));
 await p;
 assert.equal(T.lang,'pl');
 assert(messages.includes('PL interface ready'));
 assert.equal(T.root.querySelector('.welcome .focus').textContent,'Zaloguj się');
 assert.equal(T.key('back'),false);
 T.key('left');T.key('ok');
 await tick(850);
 assert.equal(loginCalls,1);assert.equal(T.visible,true);
 console.log('Welcome, remote, login cancellation: OK');
 mk.isAuthorized=true;
 mk.dispatchEvent(new w.Event('authorizationStatusDidChange'));
 await tick();
 assert.equal(T.root.querySelector('.welcome'),null);
 assert.equal(T.active().name,'home');
 assert(calls.includes('/v1/me/recommendations'));
 T.tab('library',true);await tick();T.key('right');T.key('ok');await tick();
 assert(calls.includes('/v1/me/library/playlists'));
 assert.equal(T.root.querySelector('.chip.sel').textContent,'Playlisty');
 T.tab('search',true);T.key('ok');
 assert.equal(keyboardCalls,1);
 assert.equal(T.root.querySelector('input').placeholder,'Wykonawcy, albumy, utwory…');
 T.key('back');
 T.tab('settings',true);
 assert(T.active().page.textContent.includes('Wyloguj się z konta Apple'));
 w.localStorage.setItem('amtv.search','[]');w.localStorage.setItem('amtv.lang','pl');
 T.clearAccountCache();
 assert.equal(w.localStorage.getItem('amtv.search'),null);
 assert.equal(w.localStorage.getItem('amtv.lang'),'pl');
 await assert.rejects(T.send('GET','@example.org/v1/me'));
 console.log('Account, library, playlists, search, settings, cache and origin checks: OK (simulated MusicKit)');
 mk.nowPlayingItem={id:'123',title:'Test',artistName:'Test'};
 mk.currentPlaybackTime=12;
 mk.currentPlaybackDuration=240;
 const state=value=>{mk.playbackState=value;mk.dispatchEvent(new w.Event('playbackStateDidChange'))};
 state(1);state(2);state(8);state(2);state(3);state(2);
 assert.deepEqual(playback.slice(-6),[[true,false],[true,true],[true,false],[true,true],[false,false],[true,true]]);
 T.calmNext=true;
 T.tab('now',true);await tick();
 assert(T.active().el.classList.contains('idle'));
 T.key('down');T.key('down');
 assert(T.cur().classList.contains('slideshow'));
 assert(T.cur().textContent.includes('Pokaz zdjęć'));
 T.key('ok');
 assert.equal(slideCalls,1);
 T.key('up');assert(T.cur().classList.contains('pr'));
 console.log('Playback transitions, slideshow label and remote navigation: OK');
 } finally {w.close()}
}
main().catch(e=>{console.error(e);process.exitCode=1});
