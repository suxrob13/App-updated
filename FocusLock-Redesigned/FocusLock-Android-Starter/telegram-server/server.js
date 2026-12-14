const express=require('express'); const app=express(); app.use(express.json({limit:'2kb'}));
const {BOT_TOKEN,CHAT_ID,SHARED_SECRET,PORT=3000}=process.env;
app.post('/notify',async(req,res)=>{
 if(!SHARED_SECRET||req.get('X-FocusLock-Secret')!==SHARED_SECRET)return res.sendStatus(401);
 const text='⏳ '+String(req.body.friend||'Друг').slice(0,80)+' достиг лимита FocusLock.';
 try { const r=await fetch('https://api.telegram.org/bot'+BOT_TOKEN+'/sendMessage',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({chat_id:CHAT_ID,text})}); res.sendStatus(r.ok?200:502); } catch(e){res.sendStatus(502)}
}); app.listen(PORT,()=>console.log('Notifier listening'));
