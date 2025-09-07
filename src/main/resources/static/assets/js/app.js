document.querySelectorAll('#y').forEach(n=>n.textContent = new Date().getFullYear());
const loginWrap = document.querySelector('.login-wrap');
if (loginWrap){
  const btn = loginWrap.querySelector('.login-pill');
  const dd = loginWrap.querySelector('.login-dd');
  btn.addEventListener('click', () => { dd.style.display = dd.style.display === 'block' ? 'none' : 'block'; });
  document.addEventListener('click', (e)=>{ if (!loginWrap.contains(e.target)) dd.style.display = 'none'; });
}
const burger = document.getElementById('burger'); const mobile = document.getElementById('mobileNav');
if (burger && mobile){ burger.addEventListener('click', ()=>{ mobile.style.display = mobile.style.display === 'block' ? 'none' : 'block'; }); }

// Demo: auth role store
document.querySelectorAll('.login-form').forEach(form => {
  form.addEventListener('submit', (e) => {
    e.preventDefault();
    const role = form.dataset.role || 'USER';
    const username = new FormData(form).get('username');
    const result = form.querySelector('.result');
    localStorage.setItem('authRole', role);
    if (result){ result.textContent = `Welcome ${username || ''}! Logged in as ${role} (demo).`; result.style.color = 'limegreen'; }
  });
});

// Teacher Transfer Demo Store
(function(){
  const KEY = 'transferRequests';
  function seed(){
    if(!localStorage.getItem(KEY)){
      const demo=[
        {id:'TR-1001', name:'A. Perera', stage:'principal', created: Date.now()-86400000*5},
        {id:'TR-1002', name:'B. Silva', stage:'zonal', created: Date.now()-86400000*3},
        {id:'TR-1003', name:'C. Kumari', stage:'secretary', created: Date.now()-86400000*1}
      ];
      localStorage.setItem(KEY, JSON.stringify(demo));
    }
  }
  function getAll(){ try{return JSON.parse(localStorage.getItem(KEY)||'[]');}catch(e){return []}}
  function saveAll(list){ localStorage.setItem(KEY, JSON.stringify(list)); }
  function create(data){
    const id = 'TR-' + Date.now();
    const list = getAll();
    list.push({id, stage:'principal', created: Date.now(), ...data});
    saveAll(list);
    return id;
  }
  function find(id){ return getAll().find(x=>x.id===id); }
  window.TransferDemo = {seed, getAll, saveAll, create, find};
  seed();
})();
