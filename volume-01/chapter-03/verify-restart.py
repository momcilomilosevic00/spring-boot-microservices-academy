import subprocess, time, urllib.request, json, socket
from pathlib import Path
root=Path(__file__).resolve().parent
java='java'
jar=root/'solution/target/order-service-0.0.1-SNAPSHOT.jar'
sock=socket.socket();sock.bind(('127.0.0.1',0));port=sock.getsockname()[1];sock.close()
base=f'http://127.0.0.1:{port}/api/orders'
def start(n):
    with (root/f'run-{n}.log').open('w') as log:
        p=subprocess.Popen([str(java),'-jar',str(jar),f'--server.port={port}'],stdout=log,stderr=subprocess.STDOUT)
    for _ in range(100):
        if p.poll() is not None: raise RuntimeError('Exited early')
        try:
            with urllib.request.urlopen(base, timeout=1) as r: return p,json.load(r)
        except OSError: time.sleep(.1)
    stop(p);raise RuntimeError('Startup timeout')
def stop(p):
    p.terminate()
    try: p.wait(timeout=10)
    except subprocess.TimeoutExpired: p.kill();p.wait()
def post():
    r=urllib.request.Request(base,b'{"product":"Laptop","quantity":2}',{'Content-Type':'application/json'})
    with urllib.request.urlopen(r,timeout=5) as res:
        assert res.status==201;return json.load(res)
p,orders=start(1)
try:
    assert orders==[]
    a,b=post(),post()
    assert a['id']==1 and b['id']==2
    with urllib.request.urlopen(base) as res: assert len(json.load(res))==2
finally: stop(p)
p,orders=start(2)
try:
    assert orders==[]
    assert post()['id']==1
finally: stop(p)
print('PASS: packaged JAR restart resets map and local ID generator.')
