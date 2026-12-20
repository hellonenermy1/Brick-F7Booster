"""Offline paired analysis. Only validated presentation intervals, never display refresh."""
import json
import math
import statistics as st
import sys
from pathlib import Path

SCENARIOS=('baseline','cpu','memory','mixed','long')
MATCH=('device','firmware','game','game_version','replay','renderer','layer','turbo','case',
       'brightness','resolution','settings','network','battery_band','start_thermal','room','workload')
SOURCES=('FrameTimeline','game-native')


def require(valid, reason):
    if not valid:
        raise ValueError(reason)


def number(value):
    return type(value) in (float,int) and math.isfinite(value)


def frames(row):
    require(row['source'] in SOURCES and row['verified'] is True,'unverified presentation source')
    values=row['interval_ms']
    require(type(values) is list and 100<=len(values)<=2000000 and
            all(number(x) and 0<x<=60000 for x in values),'invalid presentation intervals')
    ordered=sorted(values)
    count=len(values)
    tail=math.ceil(count/100)
    result=dict(fps=1000/st.mean(values),median=st.median(ordered),
                p95=ordered[math.ceil(count*.95)-1],p99=ordered[math.ceil(count*.99)-1],
                low1=1000/st.mean(ordered[-tail:]),duration_s=sum(values)/1000)
    for name in ('jank','dropped'):
        x=row.get(name)
        require(x is None or type(x) is int and x>=0,'invalid event count')
        result[name]=x
    for name in ('energy_mwh','peak_c','cpu_one_core_pct','gpu_busy_pct','combined_pss_mib','combined_cpu_pct','interference_ms'):
        x=row.get(name)
        require(x is None or number(x) and x>=0 and (name!='gpu_busy_pct' or x<=100),'invalid telemetry')
        result[name]=x
    return result


def analyze(rows):
    require(isinstance(rows,list) and 1<=len(rows)<=500,'run count')
    results={}
    seen=set()
    for row in rows:
        scenario=row['scenario']
        require(scenario in SCENARIOS and type(row['pair']) is int and row['pair']>=1,'pair')
        key=(scenario,row['pair'],row['arm'])
        require(row['arm'] in ('A','B') and key not in seen,'duplicate arm')
        seen.add(key)
        require(row['cooldown'] is True and all(isinstance(row['match'].get(k),str)
                and row['match'][k].strip() for k in MATCH),'missing conditions')
        require(type(row['position']) is int and row['position'] in (1,2),'order')
        data=frames(row)
        if scenario=='long':
            require(1800<=data['duration_s']<=3600,'long duration')
        results.setdefault(scenario,{}).setdefault(row['pair'],{})[row['arm']]=(row,data)
    output={}
    for scenario,runs in results.items():
        pairs=[]
        previous=None
        for index in sorted(runs):
            require(set(runs[index])=={'A','B'},'unpaired run')
            (a,x),(b,y)=runs[index]['A'],runs[index]['B']
            require(a['match']==b['match'] and a['source']==b['source'],'conditions changed')
            require(a['position']!=b['position'] and a['position']!=previous,'alternate AB and BA')
            previous=a['position']
            require(abs(y['duration_s']/x['duration_s']-1)<=.02,'duration mismatch')
            delta={k:(y[k]/x[k]-1)*100 for k in ('fps','median','p95','p99','low1')}
            flags={k:all(row.get(k) is True for row in (a,b)) for k in
                   ('protection_ok','recovery_ok','battery_ok','thermal_ok')}
            pairs.append(dict(pair=index,order='AB' if previous==1 else 'BA',A=x,B=y,
                              change_pct=delta,checks=flags))
        changes={}
        for key in pairs[0]['change_pct']:
            vals=[p['change_pct'][key] for p in pairs]
            changes[key]=dict(median=st.median(vals),min=min(vals),max=max(vals),
                              mad=st.median(abs(v-st.median(vals)) for v in vals))
        sufficient=len(pairs)>=5
        safety=all(all(p['checks'].values()) and all(p[arm][k] is not None for arm in ('A','B')
                   for k in ('energy_mwh','peak_c','jank','dropped','combined_cpu_pct','combined_pss_mib'))
                   for p in pairs)
        flag='insufficient pairs'
        if sufficient:
            if scenario=='baseline':
                flag='regression' if changes['fps']['median']< -2 or changes['p95']['median']>5 else 'within baseline thresholds'
            elif scenario=='long':
                flag='endurance review required'
            else:
                flag='target met' if changes['p95']['median']<=-5 or changes['low1']['median']>=5 else 'benefit unproven'
        output[scenario]=dict(pairs=pairs,change_pct=changes,frame_signal=flag,coverage_and_checks=safety)
    return dict(scenarios=output,missing=sorted(set(SCENARIOS)-set(output)),recommendation='Remain read-only pending device review')


if __name__=='__main__':
    path=Path(sys.argv[1])
    require(path.stat().st_size<=128*1024*1024,'input too large')
    print(json.dumps(analyze(json.loads(path.read_text())),allow_nan=False,indent=2))
