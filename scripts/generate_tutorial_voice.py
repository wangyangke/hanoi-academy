import subprocess,wave,json
from pathlib import Path
root=Path('app/src/main/assets/tutorial')
lines=[
'嗨，我是小星星！我们把两个圆环，搬到绿色终点站。',
'一次只能拿最上面的一个。先把小圆环，放到帮忙站。',
'看，大圆环不能放在小圆环上面。每个站都一样，下面大，上面小。',
'现在出发站空出来了。我们把大圆环，送到绿色终点站。',
'最后，把小圆环放在大圆环上面。两个圆环，都到家啦！',
'你学会了吗？可以再看一次，也可以开始游戏。慢慢想，小星星陪着你！']
data=[]
for i,line in enumerate(lines):
    p=root/f'step{i}.wav'
    subprocess.run(['say','-v','Tingting','-r','175','-o',str(p),'--file-format=WAVE','--data-format=LEI16@22050',line],check=True)
    with wave.open(str(p)) as f:ms=round(f.getnframes()/f.getframerate()*1000)
    data.append({'asset':p.name,'text':line,'durationMs':ms})
(root/'script.json').write_text(json.dumps(data,ensure_ascii=False,indent=2))
print(data)
