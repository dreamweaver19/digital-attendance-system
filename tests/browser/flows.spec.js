const {test, expect} = require('@playwright/test');
test.use({video:process.env.CAPTURE ? {mode:'on',size:{width:1280,height:872}} : 'off'});
const fs = require('node:fs');
const base = 'http://127.0.0.1:8080/api/';
const password = 'TestOnlyPass123!';
const button = (p,name) => p.getByRole('button',{name,exact:true});
const click = (p,name) => button(p,name).click();
const label = (p,name) => p.getByLabel(name,{exact:true});

test.beforeEach(async ({page}) => {
  await page.route('https://unpkg.com/**',route=>route.fulfill({path:'node_modules/lucide/dist/umd/lucide.min.js',contentType:'application/javascript'}));
  await page.route('https://cdn.jsdelivr.net/**',route=>route.fulfill({path:'node_modules/chart.js/dist/chart.umd.js',contentType:'application/javascript'}));
  await page.route('https://fonts.**',route=>route.abort());
});

test('registration, session switching, scoped bulk marking, history, CSV and revocation',async ({page:p,request})=>{
  const call = async (method,path,data,token,code=200) => {
    const res=await request.fetch(base+path,{method,data,headers:token?{Authorization:'Bearer '+token}:{}});
    expect(res.status(),path).toBe(code);
    return code===204 ? null : res.json();
  };
  const login = async email=>{
    await p.getByRole('tab',{name:'Sign In'}).click();
    await label(p,'Email Address').fill(email);
    await label(p,'Password').fill(password);
    await click(p,'Sign In');
    await expect(button(p,'Logout')).toBeVisible();
  };
  await p.goto('/');
  await p.getByRole('tab',{name:'Register'}).click();
  await label(p,'Full Name').fill('Test Learner');
  await label(p,'Email Address').fill('learn@example.com');
  await label(p,'Password').fill(password);
  await click(p,'Create Account');
  await click(p,'Courses');
  await expect(p.getByText('No matching courses available.')).toBeVisible();
  await click(p,'Logout');
  const admin=(await call('POST','auth/login',{email:'admin@example.com',password:'E2E-isolated-account-123'})).token;
  const teacher=await call('POST','auth/register',{email:'teacher@example.com',password,name:'Teacher'},null,201);
  const course=async code=>(await call('POST','courses',{code,name:'Class '+code,active:true},admin,201)).id;
  const a=await course('BIO'), b=await course('HIS');
  const roster='admin/courses/'+a+'/';
  const ids=[];
  for(const [name,email] of [['Test Learner','learn@example.com'],['Another Learner','other@example.com'],['Outside Student','outside@example.com']]){
    const s=await call('POST','students',{name,email},admin,201);
    ids.push(s.id);
    await call('PUT','admin/courses/'+(ids.length===3?b:a)+'/enrollments/'+s.id,null,admin,204);
  }
  await call('PUT','students/'+ids[0]+'/account?linked=true',null,admin);
  await call('PUT',roster+'faculty',{email:'teacher@example.com',promote:true},admin,204);
  await login('teacher@example.com');
  await click(p,'Students');
  await expect(p.getByText('1\u20132 of 2')).toBeVisible();
  await expect(p.getByText('Outside Student')).toHaveCount(0);
  await click(p,'Attendance');
  const dialog=p.getByRole('dialog');
  await click(p,'Mark class');
  await dialog.locator('#bulkCourse').selectOption(String(a));
  await expect(button(p,'Save 2 marks')).toBeEnabled();
  await click(p,'Set all present');
  await dialog.getByLabel(/Another Learner/).selectOption('ABSENT');
  await click(p,'Save 2 marks');
  await expect(p.getByRole('row').filter({hasText:'Another Learner'}).filter({visible:true})).toContainText('ABSENT');
  await click(p,'Mark class');
  await dialog.locator('#bulkCourse').selectOption(String(a));
  await expect(button(p,'Save 2 marks')).toBeEnabled();
  await click(p,'Set all present');
  await click(p,'Save 2 marks');
  await expect(dialog).toContainText('Duplicate');
  await dialog.locator('#bulkPeriod').fill('2');
  await click(p,'Save 2 marks');
  await expect(p.getByText('1\u20134 of 4')).toBeVisible();
  const row=p.getByRole('row').filter({hasText:'Test Learner'}).filter({hasText:'P2'});
  await click(row,'Edit attendance');
  await dialog.locator('#mAttStatus').selectOption('LATE');
  await dialog.locator('#editReason').fill('Arrival corrected');
  await click(p,'Save Changes');
  await expect(row).toContainText('LATE');
  await click(row,'History');
  await expect(dialog).toContainText('Arrival corrected');
  await click(dialog,'Close');
  await label(p,'Filter by status').selectOption('ABSENT');
  await expect(p.getByText('1\u20131 of 1')).toBeVisible();
  await click(p,'Logout');
  await login('learn@example.com');
  await click(p,'Courses');
  await expect(p.getByText('1\u20131 of 1')).toBeVisible();
  await expect(p.getByText('Class HIS')).toHaveCount(0);
  await click(p,'Attendance');
  await expect(label(p,'Filter by status')).toHaveValue('');
  await expect(p.getByText('1\u20132 of 2')).toBeVisible();
  await expect(button(p,'Mark class')).toHaveCount(0);
  const pending=p.waitForEvent('download',{timeout:8000});
  await click(p,'Export CSV');
  const csv=fs.readFileSync(await (await pending).path(),'utf8');
  expect(csv).toContain('Test Learner');
  expect(csv).not.toContain('Another Learner');
  await click(p,'Analytics');
  await expect(p.locator('#courseTrends')).toContainText('50.0%');
  await call('DELETE',roster+'enrollments/'+ids[0],null,admin,204);
  await click(p,'Courses');
  await expect(p.getByText('No matching courses available.')).toBeVisible();
  await click(p,'Logout');
  await call('DELETE',roster+'faculty/'+teacher.id,null,admin,204);
  await login('teacher@example.com');
  await click(p,'Students');
  await expect(p.getByText('No roster access')).toBeVisible();
  await expect(p.getByText('Another Learner')).toHaveCount(0);
});

test.describe('Portfolio', () => {
test('demo desktop and mobile',async ({page:p})=>{
  const pause = () => process.env.CAPTURE ? p.waitForTimeout(2400) : Promise.resolve();
  await p.goto('/?demo=1');
  await expect(p.locator('#kpiRecordVal')).toHaveText('120');
  await pause();
  if(process.env.CAPTURE) await p.screenshot({path:'docs/desktop.jpg',quality:82});
  await click(p,'Attendance');
  await pause();
  await label(p,'Filter by status').selectOption('ABSENT');
  await expect(p.getByText('1\u201310 of 15')).toBeVisible();
  await pause();
  await click(p,'Next');
  await expect(p.getByText('11\u201315 of 15')).toBeVisible();
  await click(p,'Analytics');
  await expect(p.locator('#courseTrends')).toContainText('Data Structures');
  await pause();
  await click(p,'Dashboard');
  await p.setViewportSize({width:390,height:844});
  await expect(button(p,'Open sidebar')).toBeVisible();
  await expect(p.locator('#kpiRecordVal')).toHaveText('120');
  await pause();
  if(process.env.CAPTURE) await p.screenshot({path:'docs/mobile.jpg',quality:82});
  await click(p,'Open sidebar');
  await click(p,'Attendance');
  await expect(label(p,'Filter by status')).toBeVisible();
  await pause();
});
});

test('large demo exports 1,200 unique marks and respects filters from page two',async ({page:p})=>{
  await p.goto('/?demo=1');
  await p.getByRole('link',{name:'Try 1,200 marks'}).click();
  await click(p,'Attendance');
  await expect(p.getByText('1\u201310 of 1200')).toBeVisible();
  await click(p,'Next');
  await expect(p.getByText('11\u201320 of 1200')).toBeVisible();
  const download = async () => {
    const pending = p.waitForEvent('download');
    await click(p,'Export CSV');
    const csv=fs.readFileSync(await (await pending).path(),'utf8');
    const [header,...rows]=csv.trimEnd().split('\r\n');
    expect(header).toBe('\uFEFF"Student","Date","Course","Status","Remarks","Period"');
    return rows;
  };
  const rows=await download();
  expect(rows.length).toBe(1200);
  expect(new Set(rows.map(r=>r.split(',').slice(0,3).join(','))).size).toBe(1200);
  await label(p,'Filter by status').selectOption('ABSENT');
  const absent=rows.filter(r=>r.includes('"ABSENT"'));
  expect(absent.length).toBeGreaterThan(10);
  await expect(p.getByText('1\u201310 of '+absent.length)).toBeVisible();
  expect(await download()).toEqual(absent);
});

test('authenticated class export matches both direct download and streamed file', async ({page:p,request})=>{
  test.setTimeout(150000);
  const email='admin@example.com', secret='E2E-isolated-account-123';
  const token=(await (await request.post(base+'auth/login',{data:{email,password:secret}})).json()).token;
  const send=async(path,data,method='POST')=>{
    const res=await request.fetch(base+path,{method,data,headers:{Authorization:'Bearer '+token}});
    expect(res.ok(),path+' '+res.status()).toBeTruthy();
    return res.status()===204 ? null : res.json();
  };
  const course=await send('courses',{name:'Large export',code:'VOL1200',active:true});
  const marks=[];
  for(let i=0;i<24;i++){
    const s=await send('students',{name:'Volume '+i,email:'volume'+i+'@example.com'});
    await send('admin/courses/'+course.id+'/enrollments/'+s.id,null,'PUT');
    marks.push({studentId:s.id,status:i%2?'LATE':'PRESENT'});
  }
  for(let i=0;i<50;i++){
    const date=new Date(Date.UTC(2025,0,1+i)).toISOString().slice(0,10);
    expect((await send('attendance/bulk',{courseId:course.id,date,period:1,marks})).saved).toBe(24);
  }
  // Exercise the native picker contract without opening an OS dialog in CI.
  await p.addInitScript(()=>{
    window.showSaveFilePicker=async()=>({
      createWritable:async()=>{
        const chunks=[];
        return new WritableStream({
          write(data){chunks.push(data);},
          async close(){window.savedReport=Array.from(new Uint8Array(await new Blob(chunks).arrayBuffer()));}
        });
      }
    });
  });
  await p.goto('/');
  await label(p,'Email Address').fill(email);
  await label(p,'Password').fill(secret);
  await click(p,'Sign In');
  await click(p,'Attendance');
  const stream=label(p,'Stream CSV to disk');
  await expect(stream).toBeVisible();
  await expect(stream).not.toBeChecked();
  const pending=p.waitForEvent('download');
  await click(p,'Export CSV');
  const contents=fs.readFileSync(await (await pending).path());
  const volume=contents.toString('utf8').split('\r\n').filter(r=>r.includes('"Large export"'));
  expect(volume.length).toBe(1200);
  expect(new Set(volume).size).toBe(1200);
  await stream.check();
  await click(p,'Export CSV');
  await p.waitForFunction(()=>!!window.savedReport);
  expect(Buffer.from(await p.evaluate(()=>window.savedReport)).equals(contents)).toBe(true);
  await label(p,'Filter by status').selectOption('LATE');
  await expect(stream).toBeHidden();
});
