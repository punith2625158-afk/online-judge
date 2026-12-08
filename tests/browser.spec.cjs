const {test,expect}=require('@playwright/test');
test('interactive coding workspace',async({page})=>{
 await page.goto('http://127.0.0.1:8080');
 await expect(page.locator('#title')).toHaveText('Sum of two integers');
 await page.locator('#search').fill('palindrome');
 await expect(page.locator('#catalog button')).toHaveCount(1);
 await page.locator('#catalog button').click();
 await expect(page.locator('#title')).toHaveText('Palindrome');
 await page.locator('#theme').click();
 await expect(page.locator('body')).toHaveClass('light');
 await page.locator('#account').click();
 await page.locator('#username').fill('browser_user');
 await page.locator('#password').fill('browser-test-password');
 await page.getByRole('button',{name:'Create account'}).click();
 await expect(page.locator('#account')).toContainText('browser_user');
 await page.locator('#code').fill('public class Main {public static void main(String[] args){System.out.println("NO");}}');
 await page.locator('#submit').click();
 await expect(page.locator('#result')).toContainText('WRONG ANSWER',{timeout:90000});
 await page.locator('#account').click();
 await expect(page.locator('#submit')).toBeDisabled();
});

test('blocks auth actions until initial session resolves',async({page})=>{
 let release,started;
 const gate=new Promise(r=>release=r),requested=new Promise(r=>started=r);
 await page.route('**/api/v2/session',async route=>{started();await gate;await route.fulfill({status:401,contentType:'application/json',body:'{}'});});
 await page.goto('http://127.0.0.1:8080');
 await requested;
 try{
  await expect(page.locator('#account')).toBeDisabled();
  await expect(page.locator('#submit')).toBeDisabled();
 }finally{release();}
 await expect(page.locator('#account')).toBeEnabled();
 await page.locator('#account').click();
 await page.locator('#password').fill('temporary-password');
 await page.locator('#closeDialog').click();
 await page.locator('#account').click();
 await expect(page.locator('#password')).toHaveValue('');
});

test('reference output and draft preservation in a guest workspace',async({page})=>{
 await page.goto('http://127.0.0.1:8080');
 await expect(page.locator('#title')).toHaveText('Sum of two integers');
 await page.locator('#customInput').fill('2147483647 2147483647');
 await page.locator('#referenceRun').click();
 await expect(page.locator('#referenceOutput')).toHaveText('4294967294');
 await page.locator('#customInput').fill('not a number');
 await page.locator('#referenceRun').click();
 await expect(page.locator('#referenceOutput')).toContainText('Check the input format');
 await page.locator('#code').fill('// guest draft');
 await page.locator('#search').fill('reverse');
 await page.locator('#catalog button').click();
 await page.locator('#search').fill('sum');
 await page.locator('#catalog button').click();
 await expect(page.locator('#code')).toHaveValue('// guest draft');
 await expect(page.locator('#submit')).toBeDisabled();
 await page.locator('#account').click();
 await page.locator('#username').fill('draft_test_user');
 await page.locator('#password').fill('ci-test-password-123');
 await page.getByRole('button',{name:'Create account'}).click();
 await expect(page.locator('#account')).toContainText('draft_test_user');
 await expect(page.locator('#code')).toHaveValue('// guest draft');
});

test('catalog filters, review progress and editor metrics on mobile',async({page})=>{
 await page.setViewportSize({width:390,height:844});
 const errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.goto('http://127.0.0.1:8080');
 await expect(page.locator('#catalogCount')).toHaveText('12/12');
 await page.locator('#difficultyFilter').selectOption('Hard');
 await expect(page.locator('#catalog button')).toHaveCount(2);
 await page.getByRole('button',{name:/Longest increasing subsequence/}).click();
 await page.locator('#referenceRun').click();
 await expect(page.locator('#referenceOutput')).toHaveText('4');
 await page.locator('#reviewed').click();
 await expect(page.locator('#progressLabel')).toHaveText('1 / 12 reviewed');
 await page.locator('#code').fill('class Main {\n}');
 await expect(page.locator('#lines')).toHaveText('1\n2');
 await page.reload();
 await expect(page.locator('#progressLabel')).toHaveText('1 / 12 reviewed');
 expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
 expect(errors).toEqual([]);
});

test('Java editor preserves indentation and caret on Enter',async({page})=>{
 await page.goto('http://127.0.0.1:8080');
 const editor=page.locator('#code');
 await expect(editor).toBeEnabled();
 async function edit(value,offset,key,expected,caret){
  await editor.fill(value);
  await editor.evaluate((e,n)=>{e.focus();e.setSelectionRange(n,n);},offset);
  await editor.press(key);
  await expect(editor).toHaveValue(expected);
  expect(await editor.evaluate(e=>e.selectionStart)).toBe(caret);
 }
 await edit('    int x = 1;',14,'Enter','    int x = 1;\n    ',19);
 await edit('    if (true) {',15,'Enter','    if (true) {\n        ',24);
 await edit('    if (true) {}',15,'Enter','    if (true) {\n        \n    }',24);
 await edit('    // {',8,'Enter','    // {\n    ',13);
 await edit('    String s = "{";',19,'Enter','    String s = "{";\n    ',24);
 await edit('class Main {\n    ',17,'}','class Main {\n}',14);
 await edit('        ',8,'Backspace','    ',4);
 await edit('        x',8,'Shift+Tab','    x',4);
 await edit('x',1,'Tab','x    ',5);
 await expect(page.locator('#cursor')).toHaveText('Ln 1, Col 6');
 await editor.press('Escape');
 await expect(page.locator('#download')).toBeFocused();
});

test('Java editor completes pairs, snippets and block shortcuts',async({page})=>{
 await page.goto('http://127.0.0.1:8080');
 const editor=page.locator('#code');
 await expect(editor).toBeEnabled();
 async function position(text,start,end=start){
  await editor.fill(text);
  await editor.evaluate((e,p)=>{e.focus();e.setSelectionRange(p[0],p[1]);},[start,end]);
 }
 await position('',0);
 await editor.press('{');
 await expect(editor).toHaveValue('{}');
 expect(await editor.evaluate(e=>e.selectionStart)).toBe(1);
 await editor.press('Enter');
 await expect(editor).toHaveValue('{\n    \n}');
 expect(await editor.evaluate(e=>e.selectionStart)).toBe(6);
 await position('()',1);
 await editor.press(')');
 await expect(editor).toHaveValue('()');
 expect(await editor.evaluate(e=>e.selectionStart)).toBe(2);
 await position('()',1);
 await editor.press('Backspace');
 await expect(editor).toHaveValue('');
 await position('a\nb',0,3);
 await editor.press('Tab');
 await expect(editor).toHaveValue('    a\n    b');
 await editor.press('Shift+Tab');
 await expect(editor).toHaveValue('a\nb');
 await editor.press('Control+/');
 await expect(editor).toHaveValue('// a\n// b');
 await editor.press('Control+/');
 await expect(editor).toHaveValue('a\nb');
 await position('    sout',8);
 await editor.press('Control+Space');
 await expect(page.locator('#suggestionBox')).toBeVisible();
 await expect(page.getByRole('option',{name:/sout Print a value/})).toBeVisible();
 await editor.press('Enter');
 await expect(editor).toHaveValue('    System.out.println();');
 expect(await editor.evaluate(e=>e.selectionStart)).toBe(23);
 await expect(page.locator('#suggestionBox')).toBeHidden();
 await position('// sout',7);
 await editor.press('Control+Space');
 await expect(page.locator('#suggestionBox')).toBeHidden();
});
