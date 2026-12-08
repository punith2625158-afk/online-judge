"use strict";
// A small textarea editing layer, not a Java parser or language server.
(function(root){
 const INDENT="    ", LIMIT=16000;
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
  if(!["Enter","Tab","Backspace","}"].includes(key))return null;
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
  if(key==="Tab"&&shift){
   // Outdent the current line; multiline selections keep native Shift+Tab behavior.
   if(value.slice(start,end).includes("\n"))return null;
   const fullIndent=(value.slice(lineStart).match(/^[\t ]*/)||[""])[0];
   const n=fullIndent.startsWith("\t")?1:Math.min(4,(fullIndent.match(/^ */)||[""])[0].length);
   if(!n)return null;
   return {...change(lineStart,lineStart+n,"",Math.max(lineStart,start-n)),selectionEnd:Math.max(lineStart,end-n)};
  }
  if(key==="Tab")return change(start,end,INDENT);
  if(key==="Backspace"&&start===end&&base===left&&base.length){
   const n=base.endsWith("\t")?1:Math.min(base.length,base.length%4||4);
   return change(start-n,end,"");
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
  return null;
 }
 function apply(editor,edit){
  if(editor.value.length-(edit.to-edit.from)+edit.text.length>LIMIT)return false;
  const expected=editor.value.slice(0,edit.from)+edit.text+editor.value.slice(edit.to);
  editor.setSelectionRange(edit.from,edit.to);
  // Native insertText keeps browser undo history when supported.
  let applied=false;
  try{applied=document.execCommand("insertText",false,edit.text)&&editor.value===expected;}catch{}
  if(!applied&&editor.value!==expected)editor.setRangeText(edit.text,edit.from,edit.to,"end");
  editor.setSelectionRange(edit.caret,edit.selectionEnd??edit.caret);
  editor.dispatchEvent(new Event("input",{bubbles:true}));
  return true;
 }
 function attach(editor,{onSubmit,onEscape}){
  editor.addEventListener("keydown",event=>{
   if(event.isComposing||event.keyCode===229)return;
   if((event.ctrlKey||event.metaKey)&&event.key==="Enter"){event.preventDefault();onSubmit();return;}
   if(event.key==="Escape"){onEscape();return;}
   if(event.ctrlKey||event.metaKey||event.altKey)return;
   const edit=plan(editor.value,editor.selectionStart,editor.selectionEnd,event.key,event.shiftKey);
   if(edit){event.preventDefault();apply(editor,edit);}
  });
 }
 const api={plan,attach};
 if(typeof module!=="undefined"&&module.exports)module.exports=api;
 else root.JudgeEditor=api;
})(typeof globalThis!=="undefined"?globalThis:this);
