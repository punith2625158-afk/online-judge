"use strict";
// A small textarea editing layer, not a Java parser or language server.
(function(root){
 const INDENT="    ", LIMIT=16000;
 const PAIRS={"(":")","[":"]","{":"}",'"':'"',"'":"'"};
 const CLOSERS=new Set(Object.values(PAIRS));
 const SNIPPETS=[
  ["sout","System.out.println(|);","Print a value"],
  ["soutf","System.out.printf(|);","Formatted output"],
  ["main","public static void main(String[] args) {\n    |\n}","Main method"],
  ["fori","for (int i = 0; i < |; i++) {\n    \n}","Indexed loop"],
  ["scanner","Scanner sc = new Scanner(System.in);|","Input scanner (import java.util.Scanner)"],
  ["System.out.println","System.out.println(|);","Print line"],
  ["System.out.printf","System.out.printf(|);","Formatted output"],
  ...["public","private","static","final","class","interface","record","void","int","long","double","boolean","String","return","new","import","if","else","for","while","switch","try","catch","throw","throws","break","continue","ArrayList","HashMap","HashSet","Arrays","List","Map","Set","Scanner","StringBuilder"].map(x=>[x,x+"|","Java keyword or common type"])
 ];
 function suggestions(value,start,end){
  if(start!==end||codePrefix(value.slice(0,start)).mode!=="code")return [];
  const prefix=(value.slice(0,start).match(/[A-Za-z0-9_$.]+$/)||[""])[0];
  const suffix=(value.slice(start).match(/^[A-Za-z0-9_$]+/)||[""])[0];
  const line=value.slice(value.slice(0,start).lastIndexOf("\n")+1,start);
  const indent=(line.match(/^[ \t]*/)||[""])[0];
  return SNIPPETS.filter(x=>x[0].toLowerCase().startsWith(prefix.toLowerCase())).slice(0,8).map(([label,raw,detail])=>{
   const snippet=raw.replaceAll("\n","\n"+indent), marker=snippet.indexOf("|");
   return {label,detail,edit:{from:start-prefix.length,to:end+suffix.length,text:snippet.replace("|",""),caret:start-prefix.length+marker}};
  });
 }
 function blockEdit(value,start,end,kind){
  const from=value.slice(0,start).lastIndexOf("\n")+1;
  const last=end>start&&value[end-1]==="\n"?end-1:end;
  const next=value.indexOf("\n",last),to=next<0?value.length:next;
  const old=value.slice(from,to).split("\n");
  const uncomment=kind==="comment"&&old.some(l=>l.trim())&&old.every(l=>!l.trim()||/^[ \t]*\/\//.test(l));
  const lines=old.map(line=>kind==="indent"?INDENT+line:kind==="outdent"?line.replace(/^(?:\t| {1,4})/,""):!line.trim()?line:uncomment?line.replace(/^([ \t]*)\/\/ ?/,"$1"):line.replace(/^([ \t]*)/,"$1// "));
  const text=lines.join("\n");
  if(start!==end)return {from,to,text,caret:from,selectionEnd:from+text.length};
  const before=start-from;
  const a=old[0],b=lines[0],i=(a.match(/^[ \t]*/)||[""])[0].length;
  const caret=from+(kind==="comment"&&before<i?before:Math.max(0,before+b.length-a.length));
  return {from,to,text,caret:Math.min(from+text.length,caret)};
 }
 function codePrefix(source){
  let mode="code", out="", escaped=false;
  for(let i=0;i<source.length;i++){
   const c=source[i],n=source[i+1];
   if(mode==="line"){if(c==="\n"){mode="code";out+="\n";}else out+=" ";continue;}
   if(mode==="block"){if(c==="*"&&n==="/"){mode="code";out+="  ";i++;}else out+=c==="\n"?"\n":" ";continue;}
   if(mode==="text"){if(!escaped&&source.startsWith('"""',i)){mode="code";out+="   ";i+=2;continue;}out+=c==="\n"?"\n":" ";escaped=!escaped&&c==="\\";continue;}
   if(mode==="double"||mode==="single"){
    out+=c==="\n"?"\n":" ";
    if(!escaped&&(c===(mode==="double"?'"':"'")||c==="\n"))mode="code";
    escaped=!escaped&&c==="\\";
    continue;
   }
   escaped=false;
   if(c==="/"&&n==="/"){mode="line";out+="  ";i++;}
   else if(c==="/"&&n==="*"){mode="block";out+="  ";i++;}
   else if(source.startsWith('"""',i)){mode="text";out+="   ";i+=2;}
   else if(c==='"'||c==="'"){mode=c==='"'?"double":"single";out+=" ";}
   else out+=c;
  }
  return {code:out,mode};
 }
 function plan(value,start,end,key,shift=false){
  if(key==="Comment")return blockEdit(value,start,end,"comment");
  if(!["Enter","Tab","Backspace",...Object.keys(PAIRS),...CLOSERS].includes(key))return null;
  const lineStart=value.slice(0,start).lastIndexOf("\n")+1;
  const left=value.slice(lineStart,start), right=value.slice(end);
  const base=(left.match(/^[\t ]*/)||[""])[0];
  const prefix=codePrefix(value.slice(0,start));
  const change=(from,to,text,caret=from+text.length)=>({from,to,text,caret});
  if(key==="Enter"){
   const opening=prefix.mode==="code"&&prefix.code.slice(lineStart).trimEnd().endsWith("{");
   const inner=base+(opening?INDENT:"");
   const between=opening&&start===end&&/^[\t ]*\}/.test(right);
   if(between){
    const spaces=right.match(/^[\t ]*/)[0].length;
    return change(start,end+spaces,"\n"+inner+"\n"+base,start+1+inner.length);
   }
   return change(start,end,"\n"+inner);
  }
  if(key==="Tab"&&value.slice(start,end).includes("\n"))return blockEdit(value,start,end,shift?"outdent":"indent");
  if(key==="Tab"&&shift){
   const fullIndent=(value.slice(lineStart).match(/^[\t ]*/)||[""])[0];
   const n=fullIndent.startsWith("\t")?1:Math.min(4,(fullIndent.match(/^ */)||[""])[0].length);
   if(!n)return null;
   return {...change(lineStart,lineStart+n,"",Math.max(lineStart,start-n)),selectionEnd:Math.max(lineStart,end-n)};
  }
  if(key==="Tab")return change(start,end,INDENT);
  if(key==="Backspace"&&start===end&&start>0&&Object.hasOwn(PAIRS,value[start-1])&&PAIRS[value[start-1]]===value[start])return change(start-1,end+1,"");
  if(key==="Backspace"&&start===end&&base===left&&base.length){
   const n=base.endsWith("\t")?1:Math.min(base.length,base.length%4||4);
   return change(start-n,end,"");
  }
  if(start===end&&CLOSERS.has(key)&&right[0]===key&&(prefix.mode==="code"||(key==='"'&&prefix.mode==="double")||(key==="'"&&prefix.mode==="single"))){
   // Do not skip an escaped quote.
   const slashes=(value.slice(0,start).match(/\\+$/)||[""])[0].length;
   if(key!=='"'&&key!=="'"||slashes%2===0)return change(start,end,"",start+1);
  }
  if(key==="}"&&start===end&&base===left&&prefix.mode==="code"){
   let depth=0,match=-1;
   for(let i=prefix.code.length-1;i>=0;i--){
    const c=prefix.code[i];if(c==="}")depth++;
    else if(c==="{"){if(depth===0){match=i;break;}depth--;}
   }
   if(match>=0){
    const target=(value.slice(value.slice(0,match).lastIndexOf("\n")+1,match).match(/^[\t ]*/)||[""])[0];
    if(base.length>target.length)return change(lineStart,end,target+"}");
   }
  }
  if(Object.hasOwn(PAIRS,key)&&prefix.mode==="code"){
   if(start!==end)return {...change(start,end,key+value.slice(start,end)+PAIRS[key],start+1),selectionEnd:end+1};
   if(!right||/^[\s)\]};,]/.test(right))return change(start,end,key+PAIRS[key],start+1);
  }
  return null;
 }
 function apply(editor,edit){
  if(editor.value.length-(edit.to-edit.from)+edit.text.length>LIMIT)return false;
  const expected=editor.value.slice(0,edit.from)+edit.text+editor.value.slice(edit.to);
  if(edit.from===edit.to&&!edit.text){editor.setSelectionRange(edit.caret,edit.caret);return true;}
  editor.setSelectionRange(edit.from,edit.to);
  // Native insertText keeps browser undo history when supported.
  let applied=false;
  try{applied=document.execCommand("insertText",false,edit.text)&&editor.value===expected;}catch{}
  if(!applied&&editor.value!==expected)editor.setRangeText(edit.text,edit.from,edit.to,"end");
  editor.setSelectionRange(edit.caret,edit.selectionEnd??edit.caret);
  editor.dispatchEvent(new Event("input",{bubbles:true}));
  return true;
 }
 function attach(editor,{onSubmit,onEscape,suggestionBox,suggestionButton}){
  let choices=[],active=0;
  function hide(){choices=[];if(suggestionBox){suggestionBox.hidden=true;suggestionBox.replaceChildren();}editor.setAttribute("aria-expanded","false");editor.removeAttribute("aria-activedescendant");}
  function paint(){
   if(!suggestionBox)return;
   suggestionBox.replaceChildren();
   if(!choices.length){hide();return;}
   suggestionBox.hidden=false;editor.setAttribute("aria-expanded","true");
   choices.forEach((choice,i)=>{
    const button=document.createElement("button");
    button.type="button";button.id="suggestion-"+i;button.setAttribute("role","option");button.setAttribute("aria-selected",String(i===active));button.tabIndex=-1;
    const label=document.createElement("strong"),detail=document.createElement("small");label.textContent=choice.label;detail.textContent=choice.detail;button.append(label,detail);
    button.addEventListener("pointerdown",e=>e.preventDefault());button.addEventListener("click",()=>choose(i));suggestionBox.append(button);
   });
   editor.setAttribute("aria-activedescendant","suggestion-"+active);
  }
  function show(){if(editor.disabled)return;editor.focus();choices=suggestions(editor.value,editor.selectionStart,editor.selectionEnd);active=0;paint();}
  function choose(i){const c=choices[i];hide();if(c){editor.focus();apply(editor,c.edit);}}
  if(suggestionButton)suggestionButton.addEventListener("click",show);
  editor.addEventListener("input",hide);
  editor.addEventListener("blur",hide);
  editor.addEventListener("click",hide);
  editor.addEventListener("keydown",event=>{
   if(event.isComposing||event.keyCode===229)return;
   if((event.ctrlKey||event.metaKey)&&event.key==="Enter"){event.preventDefault();hide();onSubmit();return;}
   if((event.ctrlKey||event.metaKey)&&event.code==="Space"){event.preventDefault();show();return;}
   if(choices.length){
    if(event.key==="ArrowDown"||event.key==="ArrowUp"){event.preventDefault();active=(active+(event.key==="ArrowDown"?1:-1)+choices.length)%choices.length;paint();return;}
    if(event.key==="Enter"||event.key==="Tab"&&!event.shiftKey){event.preventDefault();choose(active);return;}
    if(event.key==="Escape"){event.preventDefault();hide();return;}
    hide();
   }
   if(event.key==="Escape"){onEscape();return;}
   if((event.ctrlKey||event.metaKey)&&event.key==="/"){event.preventDefault();apply(editor,plan(editor.value,editor.selectionStart,editor.selectionEnd,"Comment"));return;}
   if(event.ctrlKey||event.metaKey||event.altKey)return;
   const edit=plan(editor.value,editor.selectionStart,editor.selectionEnd,event.key,event.shiftKey);
   if(edit){event.preventDefault();apply(editor,edit);}
  });
 }
 const api={plan,attach,suggestions};
 if(typeof module!=="undefined"&&module.exports)module.exports=api;
 else root.JudgeEditor=api;
})(typeof globalThis!=="undefined"?globalThis:this);
