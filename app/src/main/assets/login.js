(function(username,password) {
  "use strict";
  const result=(kind,message)=>JSON.stringify({kind,message});
  if(location.protocol!=="https:"||location.hostname!=="opera.egyptair.com"||
     (location.port!==""&&location.port!=="443")||location.pathname.toLowerCase()!=="/login.aspx")
    return result("error","Unexpected login destination blocked.");
  const user=document.getElementById("ctl00_cMainPage_Login1_UserName"),
        pass=document.getElementById("ctl00_cMainPage_Login1_Password"),
        button=document.getElementById("ctl00_cMainPage_Login1_LoginButton");
  if(!user||!pass||!button||user.type!=="text"||pass.type!=="password"||
     user.disabled||pass.disabled||button.disabled||
     !user.form||user.form!==pass.form||user.form!==button.form)
    return result("error","The OPERA login form has changed.");
  const target=new URL(button.getAttribute("formaction")||user.form.action||location.href,location.href);
  if(target.origin!==location.origin||target.pathname.toLowerCase()!=="/login.aspx"||
     (button.getAttribute("formmethod")||user.form.method||"get").toLowerCase()!=="post")
    return result("error","Unexpected login form destination blocked.");
  const ret=target.searchParams.get("ReturnUrl");
  if(ret&&ret.toLowerCase()!=="/fleetwatchreports/kksts.aspx")
    return result("error","Unexpected login redirect blocked.");
  user.value=username;
  pass.value=password;
  button.click();
  return result("submitted","");
})
