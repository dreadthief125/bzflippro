package dev.bzflip;

/** The control panel page. No backslashes in here on purpose: Java text blocks would treat them as escapes. */
final class DashboardPage {
    static final String HTML = """
<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>BZ Flipper</title>
<style>
:root{--bg:#0f1318;--card:#171d25;--line:#252e3a;--tx:#e8edf3;--mut:#8b98a8;--ok:#3ecf8e;--bad:#ff6b6b;--warn:#f5b84b;--acc:#f5b84b}
@media(prefers-color-scheme:light){:root{--bg:#f4f6f9;--card:#fff;--line:#dde3ea;--tx:#17202a;--mut:#5d6b7a;--ok:#0f9d63;--bad:#d64545;--warn:#b7791f;--acc:#b7791f}}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--tx);font:15px/1.45 system-ui,sans-serif}
header{display:flex;justify-content:space-between;align-items:center;padding:14px 20px;border-bottom:1px solid var(--line);position:sticky;top:0;background:var(--bg);z-index:5}
.brand{display:flex;gap:12px;align-items:center;font-size:18px}
.pill{font-size:12px;padding:3px 10px;border-radius:99px;background:var(--line);color:var(--mut)}
.pill.ok{background:rgba(62,207,142,.15);color:var(--ok)}.pill.bad{background:rgba(255,107,107,.15);color:var(--bad)}.pill.warn{background:rgba(245,184,75,.15);color:var(--warn)}
main{max-width:1100px;margin:0 auto;padding:18px;display:grid;gap:16px}
.cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:12px}
.card,.panel{background:var(--card);border:1px solid var(--line);border-radius:12px;padding:14px 16px}
.card label{display:block;color:var(--mut);font-size:12px;text-transform:uppercase;letter-spacing:.04em}
.card b{font-size:22px}
h2{margin:0 0 10px;font-size:16px}
.row{display:flex;gap:10px;flex-wrap:wrap;align-items:center}
.btn,.seg button,.mini{font:inherit;color:var(--tx);background:var(--line);border:0;border-radius:8px;padding:9px 16px;cursor:pointer}
.btn.ok{background:var(--ok);color:#06110b;font-weight:600}
.btn:disabled{opacity:.4;cursor:default}
.seg{display:inline-flex;border-radius:8px;overflow:hidden;border:1px solid var(--line)}
.seg button{border-radius:0;background:transparent}.seg button.on{background:var(--acc);color:#fff}
.mini{padding:4px 10px;font-size:12px}
.mut{color:var(--mut)}.small{font-size:13px}
.banner{padding:12px 16px;border-radius:12px;border:1px solid var(--line);background:var(--card)}
.banner.bad{border-color:var(--bad);color:var(--bad)}.banner.warn{border-color:var(--warn)}.banner.ok{border-color:var(--ok)}
.scroll{overflow-x:auto}table{width:100%;border-collapse:collapse;min-width:620px}
th{color:var(--mut);font-weight:500;font-size:12px;text-align:right;padding:6px 8px;border-bottom:1px solid var(--line)}
td{padding:8px;text-align:right;border-bottom:1px solid var(--line);white-space:nowrap}
th:first-child,td:first-child{text-align:left}td.name{white-space:normal}
.pos{color:var(--ok)}.neg{color:var(--bad)}
.sets{display:grid;grid-template-columns:repeat(auto-fit,minmax(300px,1fr));gap:14px}
.set{display:flex;justify-content:space-between;gap:12px;align-items:center;padding:10px 0;border-bottom:1px solid var(--line)}
.set input[type=number]{width:110px;padding:7px;border-radius:8px;border:1px solid var(--line);background:var(--bg);color:var(--tx);font:inherit;text-align:right}
.inp{display:flex;gap:6px;align-items:center;color:var(--mut)}
details summary{cursor:pointer;font-weight:600}
</style></head>
<body>
<header>
  <div class="brand"><b>BZ Flipper</b><span id="pill" class="pill">connecting</span></div>
  <div class="mut small" id="scan"></div>
</header>
<main>
  <div id="banner" class="banner"></div>
  <section class="cards">
    <div class="card"><label>Purse</label><b id="purse">-</b></div>
    <div class="card"><label>Coins in orders</label><b id="committed">-</b></div>
    <div class="card"><label>Profit this session</label><b id="profit">-</b></div>
    <div class="card"><label>Flips found</label><b id="count">-</b></div>
  </section>
  <section class="panel">
    <div class="row">
      <button id="start" class="btn ok">Start scanning</button>
      <button id="stop" class="btn">Stop</button>
      <div class="seg"><button id="m-alert">Alert only</button><button id="m-auto">Auto orders</button></div>
    </div>
    <p class="mut small" id="modehelp" style="margin:10px 0 0"></p>
    <p class="mut small" id="botstatus" style="margin:4px 0 0"></p>
  </section>
  <section class="panel"><h2>Flips right now</h2>
    <div class="scroll"><table><thead><tr><th>Item</th><th>Buy order at</th><th>Sell offer at</th><th>Profit each</th><th>Margin</th><th>Traded per hour</th><th>Suggested amount</th><th>Est. coins/hour</th></tr></thead><tbody id="flips"></tbody></table></div>
    <p class="mut small" id="noflips" style="display:none">No qualifying flips yet. The mod needs a few minutes of price history first, then flips appear as the market moves.</p>
  </section>
  <section class="panel"><h2>Your orders</h2>
    <div class="scroll"><table><thead><tr><th>Item</th><th>Amount</th><th>Status</th><th>Bought at</th><th>Selling at</th><th>Coins in it</th></tr></thead><tbody id="open"></tbody></table></div>
    <p class="mut small" id="noopen">No orders yet.</p>
  </section>
  <section class="panel"><h2>Finished flips</h2>
    <div class="scroll"><table><thead><tr><th>Item</th><th>Amount</th><th>Paid</th><th>Received</th><th>Profit</th></tr></thead><tbody id="trades"></tbody></table></div>
    <p class="mut small" id="notrades">No finished flips yet this session.</p>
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
const n=v=>Math.round(v).toLocaleString();
const d1=v=>Number(v).toLocaleString(undefined,{minimumFractionDigits:1,maximumFractionDigits:1});
const c=v=>{const a=Math.abs(v);return (v<0?'-':'')+(a>=1e9?(a/1e9).toFixed(2)+'B':a>=1e6?(a/1e6).toFixed(2)+'M':a>=1e3?(a/1e3).toFixed(1)+'k':Math.round(a))};
const esc=s=>String(s).replace(/[&<>]/g,m=>({'&':'&amp;','<':'&lt;','>':'&gt;'}[m]));
async function post(path,body){try{await fetch(path,{method:'POST',headers:{'X-Flipper':'1','Content-Type':'application/json'},body:JSON.stringify(body)})}catch(e){}}
const cmd=a=>post('/api/cmd',{action:a});
const SET=[
 ['taxPct','Bazaar sell tax','Your sell tax. 1.25 by default, lower with the upgrade.',0,5,0.05,'%',0],
 ['minMarginPct','Minimum margin','Profit as a percent of the buy price.',0,20,0.5,'%',0],
 ['maxMarginPct','Maximum margin','Skips suspiciously high margins, which are often price manipulation.',5,100,1,'%',0],
 ['minFlowPerHour','Minimum trading speed','Items that really trade per hour. Higher is safer and fills faster.',0,20000,50,'items/h',0],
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
 safe:{minMarginPct:3,minFlowPerHour:1000,minOrderProfit:50000,maxFractionPerItem:0.1,maxOpenOrders:3},
 balanced:{minMarginPct:2,minFlowPerHour:300,minOrderProfit:20000,maxFractionPerItem:0.2,maxOpenOrders:5},
 aggressive:{minMarginPct:1,minFlowPerHour:100,minOrderProfit:10000,maxFractionPerItem:0.3,maxOpenOrders:8}
};
function preset(p){for(const k in PRE[p])post('/api/config',{key:k,value:PRE[p][k]})}
$('start').onclick=()=>cmd('on');
$('stop').onclick=()=>cmd('off');
$('m-alert').onclick=()=>cmd('auto_off');
$('m-auto').onclick=()=>{if(confirm('Auto orders makes the mod click Bazaar menus for you. Hypixel can ban accounts for automated clicking. Continue?'))cmd('auto_on')};
const STAGE={BUY_OPEN:'Waiting for sellers',BUY_FILLED:'Bought, collecting',HOLDING:'Bought, listing',SELL_OPEN:'Waiting for buyers',SELL_FILLED:'Sold, collecting coins'};
function render(s){
  const pill=$('pill');
  if(!s.on){pill.textContent='Stopped';pill.className='pill'}
  else if(s.scanAgo<0){pill.textContent='Starting';pill.className='pill warn'}
  else{pill.textContent=s.auto?'Running: auto orders':'Running: alerts only';pill.className='pill ok'}
  $('scan').textContent=s.scanAgo<0?'No scan yet':'Last scan '+s.scanAgo+'s ago, '+n(s.products)+' products';
  const b=$('banner');
  if(s.error){b.className='banner bad';b.textContent='Last scan failed: '+s.error}
  else if(!s.on){b.className='banner';b.textContent='Stopped. Press Start scanning to look for flips.'}
  else if(s.scanAgo<0){b.className='banner warn';b.textContent='Starting up. Waiting for the first scan.'}
  else if(s.flipCount==0){b.className='banner';b.textContent='Scanning. No flips meet your settings yet. Price history builds for a few minutes first. Try the Balanced or Aggressive preset.'}
  else{b.className='banner ok';b.textContent=s.flipCount+' flip'+(s.flipCount==1?'':'s')+' found'+(s.auto?'. Auto orders is on.':'. Alerts only: place the orders yourself.')}
  $('purse').textContent=s.purse<0?'unknown':c(s.purse);
  $('committed').textContent=c(s.committed);
  const p=$('profit');p.textContent=c(s.sessionProfit);p.className=s.sessionProfit>=0?'pos':'neg';
  $('count').textContent=s.flipCount;
  $('start').disabled=s.on;$('stop').disabled=!s.on;
  $('m-alert').className=s.auto?'':'on';$('m-auto').className=s.auto?'on':'';
  $('modehelp').textContent=s.auto?'Auto orders: the mod places buy orders, collects them, and lists the items for you.':'Alert only: the mod finds flips and tells you. It never clicks anything.';
  $('botstatus').textContent=s.status=='idle'?'':'Doing now: '+s.status;
  $('flips').innerHTML=s.flips.map(f=>'<tr><td class="name">'+esc(f.name)+'</td><td>'+d1(f.buy)+'</td><td>'+d1(f.sell)+'</td><td class="pos">+'+f.profit.toFixed(2)+'</td><td>'+f.margin.toFixed(1)+'%</td><td>'+n(f.flow)+'</td><td>'+n(f.qty)+'</td><td class="pos">+'+c(f.perHour)+'</td></tr>').join('');
  $('noflips').style.display=s.flips.length?'none':'block';
  $('open').innerHTML=s.open.map(o=>'<tr><td class="name">'+esc(o.name)+'</td><td>'+n(o.qty)+'</td><td>'+(STAGE[o.stage]||o.stage)+'</td><td>'+d1(o.buy)+'</td><td>'+(o.sell>0?d1(o.sell):'-')+'</td><td>'+c(o.cost)+'</td></tr>').join('');
  $('noopen').style.display=s.open.length?'none':'block';
  $('trades').innerHTML=s.trades.map(t=>'<tr><td class="name">'+esc(t.name)+'</td><td>'+n(t.qty)+'</td><td>'+c(t.cost)+'</td><td>'+c(t.revenue)+'</td><td class="'+(t.profit>=0?'pos':'neg')+'">'+(t.profit>=0?'+':'')+c(t.profit)+'</td></tr>').join('');
  $('notrades').style.display=s.trades.length?'none':'block';
  $('debug').textContent=s.debug;
  for(const k of SET){const el=$('s-'+k[0]);const v=s.settings[k[0]];if(el&&document.activeElement!==el&&v!==undefined)el.value=k[7]?Math.round(v*100):v}
}
async function tick(){
  try{const r=await fetch('/api/state',{cache:'no-store'});render(await r.json())}
  catch(e){$('pill').textContent='Game not running';$('pill').className='pill bad'}
}
buildSettings();setInterval(tick,1000);tick();
</script>
</body></html>
""";
}
