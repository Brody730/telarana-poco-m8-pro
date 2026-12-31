import sys
t=sys.stdin.read(); 
if 'ALTO' in t: sys.exit(t.strip())
G=[];N=0
for r in t.split('RONDA')[1:]:
    f=[int(l.split()[1]) for l in r.splitlines() if len(l.split())==3 and l.split()[1] not in('0','9223372036854775807')]
    g=[(b-a)/1e6 for a,b in zip(f,f[1:])]; g=[x for x in g if x<600]; G+=g; N+=len(f)
if not G: sys.exit('sin cuadros: '+t[-160:])
G.sort(); n=len(G); print('cuadros %d | mediana %.1f ms | 95 %%: %.1f | peor %.0f | mas de 13 ms: %.1f %% | mas de 25 ms: %d | mas de 50: %d'%(N,G[n//2],G[int(n*.95)],G[-1],100*sum(x>13 for x in G)/n,sum(x>25 for x in G),sum(x>50 for x in G)))
