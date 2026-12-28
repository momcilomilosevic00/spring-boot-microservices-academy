"""Optional author/CI smoke checks. Run after mvn clean verify in the solution."""
import concurrent.futures
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import time
import urllib.request

ROOT = Path(__file__).resolve().parent
JAR = ROOT / 'solution/target/order-service-0.0.1-SNAPSHOT.jar'
JAVA = str(Path(os.environ['JAVA_HOME']) / 'bin/java') if 'JAVA_HOME' in os.environ else 'java'

def run(label, args=(), env=None, files=None, expected=None, error=None, port=None, jvm=()):
    with tempfile.TemporaryDirectory() as folder:
        cwd = Path(folder)
        for name, content in (files or {}).items():
            file = cwd / name
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text(content)
        environment = {k:v for k,v in os.environ.items() if not k.startswith(('APP_', 'SPRING_', 'SERVER_'))}
        environment.update(env or {})
        log = cwd / 'run.log'
        with log.open('w') as output:
            cmd = [JAVA, *jvm, '-jar', str(JAR)]
            if port is None:
                cmd += ['--server.port=0']
            process = subprocess.Popen(cmd + list(args), cwd=cwd, env=environment,
                                       stdout=output, stderr=subprocess.STDOUT)
            try:
                deadline = time.monotonic() + 35
                while time.monotonic() < deadline:
                    text = log.read_text(errors='replace')
                    if process.poll() is not None:
                        assert error and error.lower() in text.lower(), (label, text[-5000:])
                        assert process.returncode != 0, label
                        print('PASS', label, flush=True)
                        return
                    m = re.search(r'Tomcat started on port (\d+)', text)
                    if m and 'Started OrderServiceApplication' in text:
                        assert error is None, (label, 'unexpected successful startup')
                        listening = int(m.group(1))
                        if port is not None:
                            assert listening == port, (label, listening, port)
                        with urllib.request.urlopen(f'http://localhost:{listening}/api/orders/info', timeout=5) as resp:
                            body = json.load(resp)
                            assert resp.status == 200 and body['maxOrders'] == expected, (label, body)
                        print('PASS', label, flush=True)
                        return
                    time.sleep(.1)
                raise AssertionError((label, 'startup timeout', log.read_text()[-5000:]))
            finally:
                if process.poll() is None:
                    process.terminate()
                    try: process.wait(timeout=5)
                    except subprocess.TimeoutExpired: process.kill(); process.wait()

if __name__ == '__main__':
    assert JAR.is_file(), f'Build the chapter 2 solution first: {JAR}'
    tasks = [
       ('base', {}, 100, (), {}, None),
       ('dev', {}, 10, ('--spring.profiles.active=dev',), {}, None),
       ('prod', {}, 1000, ('--spring.profiles.active=prod',), {}, None),
       ('dev,prod', {}, 1000, ('--spring.profiles.active=dev,prod',), {}, None),
       ('prod,dev', {}, 10, ('--spring.profiles.active=prod,dev',), {}, None),
       ('APP_MAXORDERS real OS environment', {'APP_MAXORDERS':'500'}, 500, ('--spring.profiles.active=dev',), {}, None),
       ('APP_MAX_ORDERS alternative spelling', {'APP_MAX_ORDERS':'500'}, 500, ('--spring.profiles.active=dev',), {}, None),
       ('CLI beats env', {'APP_MAXORDERS':'500'}, 600, ('--app.max-orders=600',), {}, None),
       ('invalid winning CLI', {'APP_MAXORDERS':'500'}, None, ('--app.max-orders=0',), {}, 'must be greater than or equal to 1'),
       ('missing mandatory location', {}, None, ('--spring.config.location=file:./missing.properties',), {}, 'does not exist'),
       ('missing mandatory additional location', {}, None, ('--spring.config.additional-location=file:./missing.properties',), {}, 'does not exist'),
       ('optional missing location still needs values', {}, None, ('--spring.config.location=optional:file:./missing.properties',), {}, 'must not be blank'),
       ('optional missing additional location', {}, 100, ('--spring.config.additional-location=optional:file:./missing.properties',), {}, None),
       ('replace locations loses packaged required properties', {}, None, ('--spring.config.location=file:./deployment/application.properties',), {'deployment/application.properties':'server.port=9090\n'}, 'must not be blank'),
       ('additional location retains required values', {}, 200, ('--spring.config.additional-location=file:./deployment/application.properties',), {'deployment/application.properties':'app.max-orders=200\n'}, None),
       ('default-value when property absent', {}, 100, ('--spring.config.location=file:./deployment/application.properties',), {'deployment/application.properties':'app.service-name=order-service\napp.version=1.0.0\n'}, None),
    ]
    def check(t):
        label,env,expected,args,files,error=t
        run(label, args, env, files, expected, error)
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        list(pool.map(check, tasks))
    # Sequential: these runs use fixed, distinct ports rather than ephemeral ports.
    files = {'application.properties':'server.port=18082\n',
             'config/application.properties':'server.port=18083\n'}
    run('external config wins over root and packaged port', files=files, expected=100, port=18083)
    run('environment beats external config', env={'SERVER_PORT':'18084'}, files=files, expected=100, port=18084)
    run('system property beats environment', env={'SERVER_PORT':'18084'}, files=files, expected=100, port=18085, jvm=('-Dserver.port=18085',))
    run('CLI beats system property', args=('--server.port=18086',), env={'SERVER_PORT':'18084'}, files=files, expected=100, port=18086, jvm=('-Dserver.port=18085',))
    print(f'{len(tasks)+4} runtime checks passed.')
