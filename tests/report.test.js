"use strict";
const fs=require("fs"),vm=require("vm"),assert=require("node:assert/strict");
const source=fs.readFileSync(__dirname+"/../app/src/main/assets/report.js","utf8");
const cells=a=>a.map(textContent=>({textContent,colSpan:1}));
const header=["Ser","Flight","Route","STD","ETD","ATD","REG","PAX","Booked","ACType","Version","Status",""];
const rows=[
 {cells:cells(header)},
 {cells:cells(["1","DEMO 1","ZZZ","07:45","","","AAA","999","012C080Y","","","",""])},
 {cells:cells(["2","DEMO 2","ZZZ","09:00","","","BBB","100","","","","",""])},
 {cells:[{textContent:"Total",colSpan:13}]}
];
function run(action, elements, station="CAI",date="01DEC26", full="01DEC2026"){
 const context={document:{getElementById:id=>elements[id.replace("ctl00_cMainPage_","")]},Event:function(type){this.type=type;}};
 const fn=vm.runInNewContext(source,context);
 return JSON.parse(fn(action,station,date,full));
}
const result=run("inspect",{GridView1:{rows},lblHeader:{textContent:"Departure Station:  CAI  Date: Tuesday 01DEC2026 Times in Local Time GMT+2"}});
assert.equal(result.kind,"result");
assert.deepEqual(result.rows,[["07:45","AAA","012C080Y"],["09:00","BBB",""]]);
assert.equal(run("inspect",{GridView1:{rows},lblHeader:{textContent:"Departure Station: JED Date: Tuesday 01DEC2026"}}).kind,"stale");
assert.equal(run("inspect",{GridView1:{rows:[{cells:cells(["Ser","STD","REG"])}]}}).kind,"error");
assert.equal(run("inspect",{lblHeader:{textContent:"Departure Station: CAI Date: 01DEC2026"}}).kind,"noTable");
const field=()=>({value:"",dispatchEvent(){}});
const checkbox=(checked=false)=>({checked,click(){this.checked=!this.checked;}});
let clicks=0;
const elements={txtDEPStation:field(),txtDate:field(),cbShowBookedPax:checkbox(),btnSend:{click(){clicks++;}},lstType:field(),lstDomInt:field(),txtTimeFrom:field(),txtTimeTo:field(),cbLocalTime:checkbox(),cbShowCancel:checkbox(true)};
assert.equal(run("inspect",elements).kind,"form");
assert.equal(run("submit",elements).kind,"submitted");
assert.equal(elements.txtDEPStation.value,"CAI");assert.equal(elements.txtDate.value,"01DEC26");
assert.equal(elements.lstType.value,"Departure");assert.equal(elements.lstDomInt.value,"All");
assert.equal(elements.cbShowBookedPax.checked,true);assert.equal(elements.cbLocalTime.checked,true);
assert.equal(elements.cbShowCancel.checked,false);assert.equal(elements.txtTimeFrom.value,"0000");assert.equal(elements.txtTimeTo.value,"2359");assert.equal(clicks,1);
assert.equal(run("submit",{}).kind,"error");
console.log("PASS: verified header mapping, exact booked string, blank booked, stale report, missing columns, all-day defaults, checkbox, and submission.");
