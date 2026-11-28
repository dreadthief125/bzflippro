package dev.bzflip;

/** The control panel page. No backslashes in here on purpose: Java text blocks would treat them as escapes. */
final class DashboardPage {
    static final String HTML = """
<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>BZ Flipper</title>
<style>
:root{--bg:#0d1117;--card:#161c25;--card2:#1b2330;--line:#243040;--tx:#e8edf3;--mut:#8b98a8;--ok:#3ecf8e;--bad:#ff6b6b;--warn:#f5b84b;--acc:#f5b84b;--ease:cubic-bezier(.2,.8,.2,1)}
@media(prefers-color-scheme:light){:root{--bg:#f2f5f9;--card:#fff;--card2:#f7f9fc;--line:#dde3ea;--tx:#17202a;--mut:#5d6b7a;--ok:#0f9d63;--bad:#d64545;--warn:#b7791f;--acc:#b7791f}}
*{box-sizing:border-box}
body{margin:0;background:radial-gradient(1200px 500px at 70% -10%,rgba(245,184,75,.07),transparent),var(--bg);color:var(--tx);font:15px/1.45 system-ui,sans-serif}
header{display:flex;justify-content:space-between;align-items:center;padding:14px 22px;border-bottom:1px solid var(--line);position:sticky;top:0;background:rgba(13,17,23,.78);backdrop-filter:blur(10px);z-index:5}
@media(prefers-color-scheme:light){header{background:rgba(242,245,249,.8)}}
.brand{display:flex;gap:12px;align-items:center;font-size:18px}
.dot{width:10px;height:10px;border-radius:50%;background:var(--mut);transition:background .4s}
.dot.live{background:var(--ok);animation:pulse 1.8s ease-in-out infinite}
.pill{font-size:12px;padding:3px 10px;border-radius:99px;background:var(--line);color:var(--mut);transition:all .4s var(--ease)}
.pill.ok{background:rgba(62,207,142,.15);color:var(--ok)}.pill.bad{background:rgba(255,107,107,.15);color:var(--bad)}.pill.warn{background:rgba(245,184,75,.15);color:var(--warn)}
main{max-width:1120px;margin:0 auto;padding:20px;display:grid;gap:16px}
.cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:12px}
.card,.panel,.hero{background:var(--card);border:1px solid var(--line);border-radius:14px;padding:14px 16px;animation:rise .55s var(--ease) both;transition:transform .25s var(--ease),border-color .25s,box-shadow .25s}
.card:hover,.panel:hover{border-color:rgba(245,184,75,.35)}
.card:hover{transform:translateY(-2px);box-shadow:0 8px 24px rgba(0,0,0,.18)}
main>*:nth-child(1){animation-delay:.02s}main>*:nth-child(2){animation-delay:.07s}main>*:nth-child(3){animation-delay:.12s}main>*:nth-child(4){animation-delay:.17s}main>*:nth-child(5){animation-delay:.22s}main>*:nth-child(6){animation-delay:.27s}main>*:nth-child(7){animation-delay:.32s}
.card label{display:block;color:var(--mut);font-size:12px;text-transform:uppercase;letter-spacing:.05em}
.card b{font-size:22px;font-variant-numeric:tabular-nums}
.hero{background:linear-gradient(135deg,var(--card2),var(--card));display:grid;gap:8px;position:relative;overflow:hidden}
.hero::after{content:'';position:absolute;inset:0;background:linear-gradient(110deg,transparent 30%,rgba(245,184,75,.07) 50%,transparent 70%);transform:translateX(-100%);animation:sweep 5s ease-in-out infinite;pointer-events:none}
.hero .big{font-size:26px;font-weight:700;letter-spacing:-.01em}
.hero .tag{font-size:12px;text-transform:uppercase;letter-spacing:.08em;color:var(--acc)}
h2{margin:0 0 10px;font-size:16px}
.row{display:flex;gap:10px;flex-wrap:wrap;align-items:center}
.btn,.seg button,.mini{font:inherit;color:var(--tx);background:var(--line);border:0;border-radius:9px;padding:9px 16px;cursor:pointer;transition:transform .15s var(--ease),background .25s,opacity .25s,box-shadow .25s}
.btn:hover,.mini:hover{transform:translateY(-1px);box-shadow:0 6px 16px rgba(0,0,0,.2)}
.btn:active,.mini:active,.seg button:active{transform:scale(.96)}
.btn.ok{background:var(--ok);color:#06110b;font-weight:600}.btn.acc{background:var(--acc);color:#1a1203;font-weight:600}
.btn:disabled{opacity:.4;cursor:default;transform:none;box-shadow:none}
.seg{display:inline-flex;border-radius:10px;overflow:hidden;border:1px solid var(--line);position:relative}
.seg button{border-radius:0;background:transparent}.seg button.on{background:var(--acc);color:#1a1203;font-weight:600}
.mini{padding:4px 10px;font-size:12px}
.mut{color:var(--mut)}.small{font-size:13px}
.banner{padding:12px 16px;border-radius:12px;border:1px solid var(--line);background:var(--card);transition:background .4s,border-color .4s,color .4s}
.banner.bad{border-color:var(--bad);color:var(--bad)}.banner.warn{border-color:var(--warn)}.banner.ok{border-color:var(--ok)}
.scroll{overflow-x:auto}table{width:100%;border-collapse:collapse;min-width:760px}
th{color:var(--mut);font-weight:500;font-size:12px;text-align:right;padding:6px 8px;border-bottom:1px solid var(--line)}
td{padding:8px;text-align:right;border-bottom:1px solid var(--line);white-space:nowrap;font-variant-numeric:tabular-nums}
tbody tr{transition:background .2s}tbody tr:hover{background:rgba(245,184,75,.06)}
th:first-child,td:first-child{text-align:left}td.name{white-space:normal}
.pos{color:var(--ok)}.neg{color:var(--bad)}
.enter{animation:rowIn .4s var(--ease) both}.leave{animation:rowOut .25s ease both}
.sp{vertical-align:middle;overflow:visible}.sp polyline{fill:none;stroke-width:1.6;stroke-linejoin:round;stroke-linecap:round}
.s1{stroke:var(--ok)}.s2{stroke:var(--warn)}
.enter .sp polyline{stroke-dasharray:1;stroke-dashoffset:1;animation:draw 1.1s var(--ease) .15s forwards}
.meter{display:inline-block;width:46px;height:6px;border-radius:9px;background:var(--line);vertical-align:middle;overflow:hidden}
.meter i{display:block;height:100%;border-radius:9px;background:var(--ok)}
.tagc{font-size:11px;padding:2px 8px;border-radius:99px;background:var(--line);color:var(--mut)}
.tagc.lo{background:rgba(62,207,142,.15);color:var(--ok)}.tagc.hi{background:rgba(255,107,107,.15);color:var(--bad)}.tagc.mid{background:rgba(245,184,75,.15);color:var(--warn)}
.sets{display:grid;grid-template-columns:repeat(auto-fit,minmax(300px,1fr));gap:14px}
.set{display:flex;justify-content:space-between;gap:12px;align-items:center;padding:10px 0;border-bottom:1px solid var(--line)}
.set input[type=number]{width:110px;padding:7px;border-radius:8px;border:1px solid var(--line);background:var(--bg);color:var(--tx);font:inherit;text-align:right;transition:border-color .2s,box-shadow .2s}
.set input:focus{outline:none;border-color:var(--acc);box-shadow:0 0 0 3px rgba(245,184,75,.18)}
.inp{display:flex;gap:6px;align-items:center;color:var(--mut)}
details summary{cursor:pointer;font-weight:600}
@keyframes pulse{0%,100%{box-shadow:0 0 0 0 rgba(62,207,142,.55)}50%{box-shadow:0 0 0 7px rgba(62,207,142,0)}}
@keyframes rise{from{opacity:0;transform:translateY(14px)}to{opacity:1;transform:none}}
@keyframes rowIn{from{opacity:0;transform:translateX(-10px)}to{opacity:1;transform:none}}
@keyframes rowOut{to{opacity:0;transform:translateX(14px)}}
@keyframes draw{to{stroke-dashoffset:0}}
@keyframes sweep{0%,60%{transform:translateX(-100%)}100%{transform:translateX(100%)}}
@media(prefers-reduced-motion:reduce){*{animation:none!important;transition:none!important}}
</style></head>
<body>
<header>
  <div class="brand"><span id="live" class="dot"></span><b>BZ Flipper</b><span id="pill" class="pill">connecting</span></div>
  <div class="mut small" id="scan"></div>
</header>
<main>
  <div id="banner" class="banner"></div>
  <section class="hero">
    <div class="tag" id="hero-tag">Next move</div>
    <div class="big" id="hero-title">Waiting for the first flip</div>
    <div class="mut" id="hero-sub"></div>
    <div class="row" id="hero-btns" style="margin-top:4px"></div>
  </section>
  <section class="cards">
    <div class="card"><label>Purse</label><b id="purse">-</b></div>
    <div class="card"><label>Coins in orders</label><b id="committed">-</b></div>
    <div class="card"><label>Profit this session</label><b id="profit">-</b></div>
    <div class="card"><label>Profit per hour</label><b id="pph">-</b></div>
    <div class="card"><label>All-time profit</label><b id="life">-</b></div>
  </section>
  <section class="panel">
    <div class="row">
      <button id="start" class="btn ok">Start scanning</button>
      <button id="stop" class="btn">Stop</button>
      <div class="seg"><button id="m-alert">Alert only</button><button id="m-semi">Semi-auto</button><button id="m-auto">Full auto</button></div>
      <button class="btn" id="gui" title="Opens the in-game panel">In-game panel</button>
    </div>
    <p class="mut small" id="modehelp" style="margin:10px 0 0"></p>
    <p class="mut small" id="botstatus" style="margin:4px 0 0"></p>
  </section>
  <section class="panel"><h2>Flips right now</h2>
    <div class="scroll"><table><thead><tr><th>Item</th><th>Trend</th><th>Buy order at</th><th>Sell offer at</th><th>Profit each</th><th>Margin</th><th>Traded / hour</th><th>Steady</th><th>Crowd</th><th>Amount</th><th>Est. coins/hour</th></tr></thead><tbody id="flips"></tbody></table></div>
    <p class="mut small" id="noflips" style="display:none">No qualifying flips yet. The mod needs a few minutes of price history first, then flips appear as the market moves.</p>
  </section>
  <section class="panel"><h2>Your orders</h2>
    <div class="scroll"><table><thead><tr><th>Item</th><th>Amount</th><th>Status</th><th>Bought at</th><th>Selling at</th><th>Coins in it</th></tr></thead><tbody id="open"></tbody></table></div>
    <p class="mut small" id="noopen">No orders yet.</p>
  </section>
  <section class="panel"><h2>Finished flips</h2>
    <div class="scroll"><table><thead><tr><th>Item</th><th>Amount</th><th>Paid</th><th>Received</th><th>Profit</th></tr></thead><tbody id="trades"></tbody></table></div>
    <p class="mut small" id="notrades">No finished flips yet.</p>
  </section>
  <section class="panel"><h2>Settings</h2>
    <div class="row" style="margin-bottom:6px"><span class="mut small">Quick presets:</span>
      <button class="mini" onclick="preset('safe')">Safe</button>
      <button class="mini" onclick="preset('balanced')">Balanced</button>
      <button class="mini" onclick="preset('aggressive')">Aggressive</button></div>
    <div class="sets" id="sets"></div>
  </section>
  <details class="panel"><summary>Why is it not finding flips? (technical)</summary><p class="mut small" id="debug" style="margin-top:10px"></p></details>
</main>
<script>
const $=id=>document.getElementById(id);
const RM=matchMedia('(prefers-reduced-motion: reduce)').matches;
const n=v=>Math.round(v).toLocaleString();
const d1=v=>Number(v).toLocaleString(undefined,{minimumFractionDigits:1,maximumFractionDigits:1});
const c=v=>{const a=Math.abs(v);return (v<0?'-':'')+(a>=1e9?(a/1e9).toFixed(2)+'B':a>=1e6?(a/1e6).toFixed(2)+'M':a>=1e3?(a/1e3).toFixed(1)+'k':Math.round(a))};
const esc=s=>String(s).replace(/[&<>]/g,m=>({'&':'&amp;','<':'&lt;','>':'&gt;'}[m]));
async function post(path,body){try{await fetch(path,{method:'POST',headers:{'X-Flipper':'1','Content-Type':'application/json'},body:JSON.stringify(body)})}catch(e){}}
const cmd=a=>post('/api/cmd',{action:a});
function tween(el,to,fmt){
  const from=el._v===undefined?0:el._v;el._v=to;
  if(RM||from===to){el.textContent=fmt(to);return}
  const t0=performance.now(),dur=650;cancelAnimationFrame(el._r);
  const step=now=>{const k=Math.min(1,(now-t0)/dur),e=1-Math.pow(1-k,3);el.textContent=fmt(from+(to-from)*e);if(k<1)el._r=requestAnimationFrame(step)};
  el._r=requestAnimationFrame(step);
}
function sync(tb,items,keyFn,htmlFn){
  const old=tb._rows||(tb._rows=new Map());const seen=new Set();let prev=null;
  for(const it of items){
    const k=keyFn(it);seen.add(k);let tr=old.get(k);const h=htmlFn(it);
    if(!tr){tr=document.createElement('tr');tr.className='enter';tr.addEventListener('animationend',()=>tr.classList.remove('enter'));old.set(k,tr);tr._h=''}
    if(tr._h!==h){tr.innerHTML=h;tr._h=h}
    const want=prev?prev.nextSibling:tb.firstChild;
    if(tr!==want)tb.insertBefore(tr,want);
    prev=tr;
  }
  for(const [k,tr] of Array.from(old)){if(!seen.has(k)){old.delete(k);tr.classList.add('leave');setTimeout(()=>tr.remove(),260)}}
}
function spark(bids,asks){
  const all=bids.concat(asks);if(all.length<2)return '';
  const lo=Math.min.apply(null,all),hi=Math.max.apply(null,all),r=(hi-lo)||1;
  const pts=a=>a.map((v,i)=>(i*(80/Math.max(1,a.length-1))).toFixed(1)+','+(22-((v-lo)/r)*20).toFixed(1)).join(' ');
  return '<svg class="sp" viewBox="0 0 80 24" width="80" height="24"><polyline class="s1" pathLength="1" points="'+pts(asks)+'"/><polyline class="s2" pathLength="1" points="'+pts(bids)+'"/></svg>';
}
const SET=[
 ['taxPct','Bazaar sell tax','Your sell tax. 1.25 by default, lower with the upgrade.',0,5,0.05,'%',0],
 ['minMarginPct','Minimum margin','Profit as a percent of the buy price.',0,20,0.5,'%',0],
 ['maxMarginPct','Maximum margin','Skips suspiciously high margins, which are often price manipulation.',5,100,1,'%',0],
 ['minFlowPerHour','Minimum trading speed','Items that really trade per hour. Higher is safer and fills faster.',0,20000,50,'items/h',0],
 ['minReliability','Steady-spread filter','Share of recent scans that must show a similar spread.',0,100,5,'%',1],
 ['minOrderProfit','Minimum profit per order','Skips orders that would earn less than this.',0,1000000,5000,'coins',0],
 ['maxFractionPerItem','Budget per item','The most of your total coins one order may use.',5,100,5,'%',1],
 ['reserveFraction','Coins to keep spare','The mod never spends below this share.',0,50,5,'%',1],
 ['maxOpenOrders','Orders at once','How many orders it may have open.',1,14,1,'',0],
 ['maxBuyAgeMin','Cancel unfilled buy orders after','Frees the coins if nobody sells to you.',5,120,5,'min',0]
];
function buildSettings(){
  let h='';
  for(const s of SET)h+='<div class="set"><div><b>'+s[1]+'</b><div class="mut small">'+s[2]+'</div></div><div class="inp"><input type="number" id="s-'+s[0]+'" min="'+s[3]+'" max="'+s[4]+'" step="'+s[5]+'"><span>'+s[6]+'</span></div></div>';
  $('sets').innerHTML=h;
  for(const s of SET)$('s-'+s[0]).onchange=e=>{const v=parseFloat(e.target.value);if(!isNaN(v))post('/api/config',{key:s[0],value:s[7]?v/100:v})};
}
const PRE={
 safe:{minMarginPct:3,minFlowPerHour:1000,minOrderProfit:50000,maxFractionPerItem:0.1,maxOpenOrders:3,minReliability:0.7},
 balanced:{minMarginPct:2,minFlowPerHour:300,minOrderProfit:20000,maxFractionPerItem:0.2,maxOpenOrders:5,minReliability:0.5},
 aggressive:{minMarginPct:1,minFlowPerHour:100,minOrderProfit:10000,maxFractionPerItem:0.3,maxOpenOrders:8,minReliability:0.3}
};
function preset(p){for(const k in PRE[p])post('/api/config',{key:k,value:PRE[p][k]})}
$('start').onclick=()=>cmd('on');
$('stop').onclick=()=>cmd('off');
$('gui').onclick=()=>cmd('gui');
$('m-alert').onclick=()=>cmd('mode_alert');
$('m-semi').onclick=()=>cmd('mode_semi');
$('m-auto').onclick=()=>{if(confirm('Full auto makes the mod click Bazaar menus for you. Hypixel can ban accounts for automated clicking. Continue?'))cmd('mode_auto')};
const STAGE={BUY_OPEN:'Waiting for sellers',BUY_FILLED:'Filled: collect it',HOLDING:'Bought: list it',SELL_OPEN:'Waiting for buyers',SELL_FILLED:'Sold: collect coins'};
const HELP={alert:'Alert only: the mod finds flips and tells you. It never clicks anything.',semi:'Semi-auto: press the key in game (or Open in game). The mod opens the exact item page and tells you how much to buy. You place the order yourself.',auto:'Full auto: the mod places buy orders, collects them, and lists the items for you.'};
function hero(s){
  const sg=s.suggestion&&s.suggestion.ageSec<900?s.suggestion:null;const f=s.flips[0];
  let tag='Next move',title='Waiting for the first flip',sub='',btns='',amount=0;
  if(sg){tag='Suggested just now';title='Buy '+n(sg.qty)+' x '+esc(sg.name);sub='Buy order at '+d1(sg.buy)+' each (about '+c(sg.total)+' coins), sell near '+d1(sg.sell)+'. Profit about '+c(sg.profit)+'.';amount=sg.qty}
  else if(f){tag='Best flip right now';title=esc(f.name);sub='Buy order at '+d1(f.buy)+', sell offer at '+d1(f.sell)+', profit '+f.profit.toFixed(2)+' each. Suggested amount '+n(f.qty)+'.';amount=f.qty}
  if(s.mode=='semi'&&(sg||f))tag+=' (press '+esc(s.key)+' in game)';
  if(hero._t!==title+sub+tag){hero._t=title+sub+tag;$('hero-tag').textContent=tag;$('hero-title').innerHTML=title;$('hero-sub').textContent=sub;
    btns=amount?'<button class="btn acc" id="h-copy">Copy amount</button><button class="btn" id="h-open">Open in game</button>':'';
    $('hero-btns').innerHTML=btns;
    if(amount){$('h-copy').onclick=()=>{navigator.clipboard.writeText(String(amount));$('h-copy').textContent='Copied';setTimeout(()=>{const b=$('h-copy');if(b)b.textContent='Copy amount'},1200)};$('h-open').onclick=()=>cmd('next')}}
}
function render(s){
  const pill=$('pill');
  $('live').className='dot'+(s.on&&s.scanAgo>=0?' live':'');
  if(!s.on){pill.textContent='Stopped';pill.className='pill'}
  else if(s.scanAgo<0){pill.textContent='Starting';pill.className='pill warn'}
  else{pill.textContent={alert:'Running: alerts only',semi:'Running: semi-auto',auto:'Running: full auto'}[s.mode];pill.className='pill ok'}
  $('scan').textContent=s.scanAgo<0?'No scan yet':'Last scan '+s.scanAgo+'s ago, '+n(s.products)+' products';
  const b=$('banner');
  if(s.error){b.className='banner bad';b.textContent='Last scan failed: '+s.error}
  else if(!s.on){b.className='banner';b.textContent='Stopped. Press Start scanning to look for flips.'}
  else if(s.scanAgo<0){b.className='banner warn';b.textContent='Starting up. Waiting for the first scan.'}
  else if(s.flipCount==0){b.className='banner';b.textContent='Scanning. No flips meet your settings yet. Price history builds for a few minutes first. Try the Balanced or Aggressive preset.'}
  else{b.className='banner ok';b.textContent=s.flipCount+' flip'+(s.flipCount==1?'':'s')+' found.'}
  tween($('purse'),Math.max(0,s.purse),c);
  tween($('committed'),s.committed,c);
  tween($('profit'),s.sessionProfit,c);$('profit').className=s.sessionProfit>=0?'pos':'neg';
  tween($('pph'),s.profitPerHour,c);
  tween($('life'),s.lifetime,c);$('life').className=s.lifetime>=0?'pos':'neg';
  $('start').disabled=s.on;$('stop').disabled=!s.on;
  for(const m of ['alert','semi','auto'])$('m-'+m).className=s.mode==m?'on':'';
  $('modehelp').textContent=HELP[s.mode];
  $('botstatus').textContent=s.status=='idle'?'':'Doing now: '+s.status;
  hero(s);
  sync($('flips'),s.flips,f=>f.id,f=>{
    const crowd=f.top<8?['lo','Low']:f.top<25?['mid','Medium']:['hi','High'];
    return '<td class="name">'+esc(f.name)+'</td><td>'+spark(f.bids,f.asks)+'</td><td>'+d1(f.buy)+'</td><td>'+d1(f.sell)+'</td><td class="pos">+'+f.profit.toFixed(2)+'</td><td>'+f.margin.toFixed(1)+'%</td><td>'+n(f.flow)+'</td><td><span class="meter"><i style="width:'+Math.round(f.rel*100)+'%"></i></span></td><td><span class="tagc '+crowd[0]+'">'+crowd[1]+'</span></td><td>'+n(f.qty)+'</td><td class="pos">+'+c(f.perHour)+'</td>'});
  $('noflips').style.display=s.flips.length?'none':'block';
  sync($('open'),s.open,o=>o.name+o.qty,o=>'<td class="name">'+esc(o.name)+'</td><td>'+n(o.qty)+'</td><td>'+(STAGE[o.stage]||o.stage)+'</td><td>'+d1(o.buy)+'</td><td>'+(o.sell>0?d1(o.sell):'-')+'</td><td>'+c(o.cost)+'</td>');
  $('noopen').style.display=s.open.length?'none':'block';
  sync($('trades'),s.trades,t=>t.name+t.qty+t.cost+t.revenue,t=>'<td class="name">'+esc(t.name)+'</td><td>'+n(t.qty)+'</td><td>'+c(t.cost)+'</td><td>'+c(t.revenue)+'</td><td class="'+(t.profit>=0?'pos':'neg')+'">'+(t.profit>=0?'+':'')+c(t.profit)+'</td>');
  $('notrades').style.display=s.trades.length?'none':'block';
  $('debug').textContent=s.debug;
  for(const k of SET){const el=$('s-'+k[0]);const v=s.settings[k[0]];if(el&&document.activeElement!==el&&v!==undefined)el.value=k[7]?Math.round(v*100):v}
}
async function tick(){
  try{const r=await fetch('/api/state',{cache:'no-store'});render(await r.json())}
  catch(e){$('pill').textContent='Game not running';$('pill').className='pill bad';$('live').className='dot'}
}
buildSettings();setInterval(tick,1000);tick();
</script>
</body></html>
""";
}
