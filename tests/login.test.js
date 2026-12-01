"use strict";
const fs=require("fs"),vm=require("vm"),assert=require("node:assert/strict");
const source=fs.readFileSync(__dirname+"/../app/src/main/assets/login.js","utf8");
const url="https://opera.egyptair.com/login.aspx?ReturnUrl=%2fFleetWatchReports%2fKKSTS.aspx";
function run({href=url,action=url,method="post",sameForm=true,redirect="",disabled=false}={}){
 const loc=new URL(href),form={action,method};
 const user={type:"text",form,value:""},pass={type:"password",form:sameForm?form:{},value:""};
 let clicks=0;
 const btn={form,disabled,getAttribute:k=>k==="formaction"?redirect:null,click(){clicks++;}};
 const els={ctl00_cMainPage_Login1_UserName:user,ctl00_cMainPage_Login1_Password:pass,ctl00_cMainPage_Login1_LoginButton:btn};
 const fn=vm.runInNewContext(source,{URL,location:loc,document:{getElementById:id=>els[id]}});
 const answer=JSON.parse(fn("test-login","test-password"));
 return {answer,user,pass,clicks};
}
let valid=run();assert.equal(valid.answer.kind,"submitted");assert.equal(valid.clicks,1);assert.equal(valid.user.value,"test-login");assert.equal(valid.pass.value,"test-password");
for(const bad of [
 {href:"http://opera.egyptair.com/login.aspx"},
 {href:"https://example.test/login.aspx"},
 {href:"https://opera.egyptair.com/other.aspx"},
 {action:"https://example.test/login.aspx"},
 {action:"https://opera.egyptair.com/login.aspx?ReturnUrl=%2Fadmin.aspx"},
 {method:"get"},{sameForm:false},{disabled:true},{redirect:"https://example.test/login.aspx"}
]){
 const r=run(bad);assert.equal(r.answer.kind,"error");assert.equal(r.clicks,0);assert.equal(r.pass.value,"");
}
console.log("PASS: login auto-submit, HTTPS origin/path, form ownership, POST-only, and redirect checks.");
