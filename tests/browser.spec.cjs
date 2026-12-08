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
