// A single read-only inspector and three UI actions for the verified OPERA report.
(function(action, station, date, fullDate) {
  "use strict";
  const by = id => document.getElementById("ctl00_cMainPage_" + id);
  const clean = v => String(v == null ? "" : v).replace(/\s+/g, " ").trim();
  const txt = e => clean(e && e.textContent);
  const norm = s => clean(s).toUpperCase();
  function answer(value) { return JSON.stringify(value); }
  const stationBox = by("txtDEPStation"), dateBox = by("txtDate");
  const form = stationBox && dateBox && by("cbShowBookedPax") && by("btnSend");
  const header = txt(by("lblHeader"));
  const table = by("GridView1");
  if (action === "submit") {
    if (!form) return answer({kind:"error",message:"The OPERA search form has changed."});
    function value(el, v) { el.value=v; el.dispatchEvent(new Event("change",{bubbles:true})); }
    function check(id, v) {
      const e=by(id);
      if(e && e.checked!==v) e.click();
    }
    value(stationBox, station);
    value(dateBox, date);
    if(by("lstType")) value(by("lstType"),"Departure");
    if(by("lstDomInt")) value(by("lstDomInt"),"All");
    if(by("txtTimeFrom")) value(by("txtTimeFrom"),"0000");
    if(by("txtTimeTo")) value(by("txtTimeTo"),"2359");
    check("cbLocalTime",true);
    check("cbShowBookedPax",true);
    ["cbShowCancel","cbDisplayInTransit","cbShowRTR","cbDisplayOnTransit"].forEach(k=>check(k,false));
    if (!by("cbShowBookedPax").checked) return answer({kind:"error",message:"Could not enable Display Booked PAX."});
    // Use the page's actual submit button, so Web Forms state and validation are retained.
    by("btnSend").click();
    return answer({kind:"submitted"});
  }
  if (action === "newSearch") {
    const link=by("lbNewSearch");
    if (!link) return answer({kind:"error",message:"New Search is unavailable."});
    link.click();
    return answer({kind:"submitted"});
  }
  if (form) {
    const warnings=["lblDateStatus","lblStationStatus","lblDEPStationStatus","lblMessage","lblError"]
      .map(k=>txt(by(k))).filter(Boolean);
    return answer({kind:"form",message:warnings.join(" • ")});
  }
  if (!table) return answer({kind:"noTable",header:header});
  const all=Array.from(table.rows);
  let headerIndex=-1, cols=[];
  for(let i=0;i<all.length;i++){
    const names=Array.from(all[i].cells,c=>norm(c.textContent));
    const positions=["STD","REG","BOOKED"].map(k=>names.indexOf(k));
    if(positions.every(p=>p>=0)){headerIndex=i;cols=positions;break;}
  }
  if(headerIndex<0) return answer({kind:"error",message:"The STD, REG or Booked column is missing."});
  const expected=norm(header);
  const matches=expected.includes("DEPARTURE STATION: "+station.toUpperCase()+" ") &&
      expected.includes(fullDate.toUpperCase());
  if(!matches) return answer({kind:"stale",header:header});
  const rows=[];
  for(const r of all.slice(headerIndex+1)){
    if(r.cells.length<=Math.max(...cols) || Array.from(r.cells).some(c=>c.colSpan>1)) continue;
    if(!/^\d+$/.test(txt(r.cells[0]))) continue; // only actual flight rows, not totals or pager
    rows.push(cols.map(i=>txt(r.cells[i])));
  }
  return answer({kind:"result",rows:rows,header:header});
})
