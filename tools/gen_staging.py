import re,json,sys
R=sys.argv[1]
doc=open(R+'/docs/SKILL_STAGING.md').read()
cards={c['id']:c for c in json.load(open(R+'/content/cards.json'))['cards']}
market=json.load(open(R+'/content/market.json'))
MOT={'M1':'dash','M2':'chant','M3':'summon','M4':'slam','M5':'sweep','M6':'hex','M7':'ward'}
POSE={'dash':'strike','slam':'strike','sweep':'strike','chant':'cast','summon':'cast','hex':'cast','ward':'cast'}
PROP={'dash':'swing','slam':'swing','sweep':'swing','chant':'glow','summon':'point','hex':'point','ward':'glow'}
PT={'P1':'runeRing','P2':'motes','P3':'trail','P4':'burst','P5':'shockRing','P6':'shards','P7':'glyphStream','P8':'converge','P9':'fallDown','P10':'embers'}
EXTRA={('doubao','AI 生成视频'):'vid',('gpt','防御龙（生图）'):'guard',('cursor','Tab 补全'):'tab',
       ('nemotron','CUDA 加持'):'cuda',('rwkv','RNN 复活'):'rnn',('ascend','CANN 适配'):'cann'}
FORMS={'kimi':('kimi','kimi_v4','kimi_v3'),'doubao':(None,None,'doubao_v2'),'qianwen':('qianwen','qianwen_v3','qianwen_v2'),
 'gpt':('gpt','gpt_v2','gpt_v3'),'claude':('claude','claude_maid','claude_noble'),'deepseek':('deepseek',None,'deepseek_v2'),
 'gemini':('gemini',None,'gemini_v2'),'grok':('grok','grok_v3','grok_v2'),'glm':('glm','glm_v3','glm_v2'),
 'minimax':('minimax_tech_q','minimax_tech_m','minimax_tech_l'),'stepfun':('stepfun_q','stepfun','stepfun_v2'),
 'mimo':('mimo_tech_s','mimo_tech_m','mimo_tech_l')}
secs=re.split(r'\n### \d+\. ',doc)
actors={}
for s in secs[1:]:
    aid=re.match(r'.*?（(\w+)）',s).group(1)
    prop=re.search(r'\*\*道具：(.+?)[。（*]',s).group(1)
    names={sk['name']:sk['id'] for sk in cards.get(aid,{}).get('skills',[])}
    skills={}
    for name,mc,act,fx,pt in re.findall(r'^\| ([^|]+?) \| (M\d) \S+ \| ([^|]+?) \| ([^|]+?) \| ([^|]+?) \|$',s,re.M):
        name=name.strip(); sid=names.get(name) or EXTRA.get((aid,name))
        assert sid,(aid,name)
        fxm=re.match(r'\s*(\w+)\s*→\s*(\w+)',fx)
        m=MOT[mc]
        e={'motion':m,'pose':POSE[m],'propAction':PROP[m],'fx':fxm.group(1),'end':fxm.group(2),
           'particles':list(dict.fromkeys(PT[p] for p in re.findall(r'P\d+',pt)))}
        if aid=='qianwen' and sid=='oss': e['target']='foe'
        skills[sid]=e
    q,mid,full=FORMS.get(aid,(None,None,aid))
    titles=market[aid].get('titles') or []
    a={'prop':prop,'forms':{'q':q,'mid':mid,'full':full},'skills':skills}
    if titles: a['ult']={'name':titles[-1]}
    actors[aid]=a
out={'_note':'1.6 技能演出数据（系统维护，前端只读）。设计见 docs/SKILL_STAGING.md。没写的角色和技能按现在的方式播。只管表现，不改伤害、命中和结算时机。',
 'forms':{'midRank':4,'fullRank':8,'_note':'按这位 AI 娘自己的累计消费档位（Market.tier，0–11）选形态：0–3 Q 版，4–7 中形态，8–11 完整体。图名对应 art/hd/<名>.png；null = 还没画，先用现在的战斗形象。'},
 'ultBeats':{'windup':0.6,'charge':0.8,'cutin':0.6,'release':0.8,'recover':0.5},
 'actors':actors}
json.dump(out,open(R+'/content/staging.json','w'),ensure_ascii=False,indent=1)
print(len(actors),'actors')
