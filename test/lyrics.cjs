const { JSDOM } = require('jsdom');
const { readFileSync } = require('node:fs');
const { join } = require('node:path');
const assert = require('node:assert/strict');
const settle = () => new Promise(resolve => setTimeout(resolve, 10));

async function main() {
  const dom = new JSDOM('<!doctype html><html><head></head><body></body></html>', {
    url: 'https://music.apple.com/pl/search', runScripts: 'outside-only', pretendToBeVisual: true
  });
  const w = dom.window;
  w.Element.prototype.animate = () => ({pause(){},play(){},cancel(){}});
  Object.defineProperty(w.navigator,'language',{value:'pl-PL'});
  const words = '<tt:tt xmlns:tt="http://www.w3.org/ns/ttml"><tt:body><tt:div>' +
    '<tt:p><tt:span begin="0ms" end="2s">Jeden</tt:span> <tt:span begin="2s" end="5s">dwa</tt:span></tt:p>' +
    '<tt:p begin="00:00:06.0" end="0:11.0">Druga linia</tt:p></tt:div></tt:body></tt:tt>';
  const verse = '<tt><body><p begin="0s">Pierwszy wers</p><p begin="6s" end="12s">Drugi wers</p></body></tt>';
  const plain = '<tt><body><p>Bez znaczników czasu</p></body></tt>';
  const mock = ttml => ({data:{data:[{attributes:{ttml}}]}});
  const requests = [], log = [];
  let delayed, auto = true, shows = 0;
  const lookups = [];
  let online = false, captions = false;
  const recording = id => ({id,type:'songs',attributes:{
    name:'Próba '+id,artistName:'Wykonawca',albumName:'Album',durationInMillis:120000
  }});
  const lib = {id:'i.sample',songId:'i.sample',attributes:{name:'Próba',playParams:{catalogId:'123'}}};
  const mk = Object.assign(new w.EventTarget(),{
    isAuthorized:true, playbackState:2, currentPlaybackTime:1, currentPlaybackDuration:120,
    pause(){this.playbackState=3;}, play(){this.playbackState=2;},
    storefrontId:'pl', nowPlayingItem:lib, queue:{items:[lib,{title:'Następny utwór'}],position:0},
    api:{music: async (path, params) => {
      requests.push(path);
      if (path === '/v1/me/library/songs/i.other') {
        assert.equal(params.include,'catalog');
        return {data:{data:[{relationships:{catalog:{data:[{id:'567'}]}}}]}};
      }
      if (path === '/v1/catalog/pl/songs/123/syllable-lyrics') return mock(words);
      if (path === '/v1/catalog/pl/songs/567/syllable-lyrics') return mock(plain);
      if (path === '/v1/catalog/pl/songs/567/lyrics') return mock(verse);
      if (path === '/v1/catalog/pl/songs/777/syllable-lyrics') return new Promise(r=>{ delayed = r; });
      if (path.startsWith('/v1/catalog/pl/songs/888/')) return mock(plain);
      return {data:{data:[]}};
    }}
  });
  w.MusicKit = {getInstance:()=>mk};
  w.fetch = async url => {
    assert.equal(url.origin,'https://amp-api.music.apple.com');
    return {ok:true,status:200,json:async()=>({data:[{id:'pl'}]})};
  };
  w.AmtvNative = {mode(){},lang(){},ready(){},playing(){},status(){},capability:v=>log.push(v),
    onlineLyrics:()=>online, setOnlineLyrics:on=>{online=on},
    slideCaptions:()=>captions, setSlideCaptions:on=>{captions=on},
    requestLyrics(...args){lookups.push({argc:args.length, ...w.__tv.pendingLookup()})},
    autoSlides:()=>auto, setAutoSlides:on=>{auto=on}, startSlideshow:()=>{shows++}};
  try {
    for (const name of ['page','brand','tv_i18n','tv_core','tv_screens','tv_player']) {
      w.eval(readFileSync(join(__dirname,'..','amtv','res','raw',name+'.js'),'utf8'));
    }
    const T=w.__tv, fire=e=>mk.dispatchEvent(new w.Event(e));
    const one=q=>T.root.querySelector(q);
    const change=async np=>{ mk.nowPlayingItem=np; fire('nowPlayingItemDidChange'); await settle(); };
    const go=t=>{ mk.currentPlaybackTime=t; fire('playbackTimeDidChange'); };
    T.isFavorite=async()=>false; // keep the entire test local
    const start=T.boot(); await settle(); fire('authReflectionDidComplete'); await start;
    T.onPlay(); await settle();
    assert.equal(T.active().name,'now');
    assert.equal(one('.np .ln.act .cur').textContent,'Jeden');
    assert(log.includes('lyrics words'));
    assert(!requests.some(p=>p.includes('/songs/i.sample')));
    go(7);
    assert.equal(one('.np .ln.act').textContent,'Druga linia');
    assert.equal(T.root.querySelectorAll('.ln.act').length,1);
    go(3);
    assert.equal(one('.ln.act .cur').textContent,'dwa');
    assert.equal(T.root.querySelectorAll('.ln.act').length,1);
    mk.playbackState=3; fire('playbackStateDidChange');
    assert.equal(one('.ln.act .cur').style.transition,'none');
    const stopped=one('.ln.act .cur').style.backgroundPosition;
    assert(stopped.includes('60%'),stopped);
    mk.playbackState=2; fire('playbackStateDidChange');
    assert(one('.ln.act .cur').style.transition.includes('linear'));
    Object.defineProperty(w.document,'hidden',{value:true,configurable:true});
    w.document.dispatchEvent(new w.Event('visibilitychange'));
    mk.currentPlaybackTime=7;
    Object.defineProperty(w.document,'hidden',{value:false,configurable:true});
    w.document.dispatchEvent(new w.Event('visibilitychange')); await settle();
    assert.equal(one('.ln.act').textContent,'Druga linia');
    const lyr=one('[aria-label="Tekst utworu"]');
    T.focus(lyr); T.key('ok'); // wake the controls
    T.key('ok'); assert.equal(w.localStorage.getItem('amtv.lyrics'),'0');
    assert.equal(one('.ln'),null);
    T.key('ok'); await settle(); go(1);
    assert.equal(one('.ln.act .cur').textContent,'Jeden');
    assert.equal(requests.filter(p=>p.endsWith('/123/syllable-lyrics')).length,1);
    await change({id:'i.other',type:'library-songs'});
    assert.equal(one('.ln.act').textContent,'Pierwszy wers');
    assert(log.includes('lyrics lines'));
    await change({id:'777'});
    await change({id:'888'});
    delayed(mock(words)); await settle();
    assert.equal(one('.ln'),null);
    assert.equal(one('.no-synced').textContent,'Brak zsynchronizowanego tekstu');
    assert(one('.upn').textContent.includes('Następny utwór'));
    await change({id:'999',attributes:{hasLyrics:false}});
    assert(!requests.some(p=>p.includes('/999/')));
    await change(lib);
    assert.equal(one('.ln.act .cur').textContent,'Jeden');
    console.log('Lyrics: timestamps, library IDs, pause, seek, visibility, stale replies and fallback OK');
    // Sample the caption independently of the visible player and its animation timers.
    const hide=hidden=>{
      Object.defineProperty(w.document,'hidden',{value:hidden,configurable:true});
      w.document.dispatchEvent(new w.Event('visibilitychange'));
    };
    hide(true);
    go(3);
    const frame=T.captionFrame();
    assert.equal(frame.line,'Jeden dwa');
    assert.equal(frame.next,'Druga linia');
    assert.equal(frame.prefix.trim(),'Jeden');
    assert.equal(frame.current,'dwa');
    assert(frame.fraction>0 && frame.fraction<1);
    assert.equal(T.movieAudio('pause'),true);
    assert.equal(mk.playbackState,3);
    assert.equal(T.captionFrame(),null);
    assert.equal(T.movieAudio('pause'),false);
    assert.equal(T.movieAudio('resume'),true);
    await settle();
    assert.equal(mk.playbackState,2);
    assert.equal(T.movieAudio('pause'),true);
    T.movieAudio('cancel');
    assert.equal(T.movieAudio('resume'),false);
    assert.equal(mk.playbackState,3);
    assert.equal(T.movieAudio('pause'),false);
    assert.equal(T.movieAudio('resume'),false);
    mk.playbackState=2;
    assert.equal(T.movieAudio('pause'),true);
    mk.nowPlayingItem=recording('9999');
    T.movieAudio('resume'); await settle();
    assert.equal(mk.playbackState,3);
    mk.nowPlayingItem=lib;
    console.log('SkyFolio movie interruption, resume, exit, manual pause and song change OK');
    mk.playbackState=3; fire('playbackStateDidChange');
    assert.equal(T.captionFrame(),null);
    mk.playbackState=2; fire('playbackStateDidChange');
    go(7);
    assert.equal(T.captionFrame().line,'Druga linia');
    go(21);
    assert.equal(T.captionFrame(),null);
    hide(false); await settle(); go(1);
    console.log('SkyFolio: hidden captions, word progress, pause, end of lyrics OK');

    await change(recording('1001'));
    assert.equal(lookups.length,0,'Disabled lookup must not disclose track metadata');
    online=true;
    await change(recording('123'));
    assert.equal(one('.ln.act .cur').textContent,'Jeden');
    assert.equal(lookups.length,0,'Timed Apple lyrics take priority');
    await change(recording('1002'));
    assert.equal(lookups.length,1);
    const {seq,...metadata}=lookups[0];
    assert(Number.isInteger(seq) && seq>0);
    assert.deepEqual(metadata,{argc:0,title:'Próba 1002',artist:'Wykonawca',album:'Album',duration:120});
    T.gotLookup(seq,{synced:'[00:00.10]Test A\n[00:04.00]\n[00:12.20]Test B\n[00:20.00]Test C',plain:''});
    await settle();
    assert.equal(one('.ln.act').textContent,'Test A');
    assert.equal(T.captionFrame().line,'Test A');
    hide(true); go(8);
    assert.equal(T.captionFrame(),null,'An empty LRC timestamp marks an instrumental break');
    go(14);
    assert.equal(T.captionFrame().line,'Test B');
    hide(false); await settle();
    assert.equal(one('.ln.act').textContent,'Test B');
    go(1);
    assert.equal(T.captionFrame().line,'Test A');

    await change(recording('1003'));
    await change(recording('1004'));
    assert.equal(lookups.length,3);
    const stale=lookups[1].seq, fresh=lookups[2].seq;
    assert.notEqual(stale,fresh);
    T.gotLookup(stale,{synced:'[00:00.10]Spóźniona odpowiedź\n[00:20.00]Poprzedni utwór',plain:''});
    await settle();
    assert.equal(T.captionFrame(),null);
    assert(!one('.np').textContent.includes('Spóźniona odpowiedź'));
    T.gotLookup(fresh,{plain:'Tekst testowy\nBez synchronizacji'});
    await settle();
    assert(one('.plain-lyrics').textContent.includes('Tekst testowy'));
    assert.equal(T.captionFrame(),null,'Plain text must not be presented as synchronized');
    await change(recording('1005'));
    assert.equal(lookups.length,4);
    T.gotLookup(lookups[3].seq,{}); await settle();
    assert.equal(T.captionFrame(),null);
    assert.equal(one('.plain-lyrics'),null);
    assert(one('.no-synced'));
    online=false;
    await change(recording('1006'));
    assert.equal(lookups.length,4);
    await change(lib);
    console.log('Online lyrics: opt-out, Apple priority, metadata, LRC, instrumental break, stale replies, plain and empty results OK');
    T.focus(one('.tb.big'));
    T.key('down'); T.key('down'); T.key('right');
    assert.equal(T.cur().textContent,'Po minucie');
    T.key('hold'); assert.equal(auto,true);
    T.key('ok'); assert.equal(auto,false);
    T.key('left'); T.key('ok'); assert.equal(shows,1);
    T.tab('settings',true);
    assert(T.cur().textContent.includes('Automatyczny pokaz zdjęć'));
    assert.equal(T.cur().getAttribute('aria-checked'),'false');
    T.key('ok'); assert.equal(auto,true);
    assert.equal(one('.np .auto-slides').getAttribute('aria-checked'),'true');
    T.key('ok'); assert.equal(auto,false);
    T.key('down'); assert.equal(T.cur(),one('.slide-captions'));
    T.key('hold'); assert.equal(captions,false);
    T.key('ok'); assert.equal(captions,true);
    assert.equal(online,false); assert.equal(auto,false);
    T.key('down'); assert.equal(T.cur(),one('.online-lyrics'));
    T.key('ok'); assert.equal(online,true);
    assert.equal(auto,false); assert.equal(captions,true);
    T.key('ok'); assert.equal(online,false);
    T.destroy();
    console.log('SkyFolio: three independent settings, manual start and long-press behavior OK');
  } finally {w.close();}
}
main().catch(e=>{console.error(e);process.exitCode=1;});
