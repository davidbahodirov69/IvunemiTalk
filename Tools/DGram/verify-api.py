"""Run only on the ephemeral runner. Never print credential material."""
import os
import pathlib
import re
import sys
import subprocess
import zipfile

root = pathlib.Path('TMessagesProj/src/main/java/org/telegram')
path = root / 'messenger/BuildVars.java'
baseline = subprocess.check_output(['git', 'show', 'HEAD:' + str(path)], text=True)
login = (root / 'ui/LoginActivity.java').read_text()
api_id = os.environ['APP_ID'].strip()
api_hash = os.environ['APP_HASH'].strip()

def require(ok, message):
    if not ok:
        raise SystemExit(message)

id_pattern = r'public static int APP_ID = (\d+);'
hash_pattern = r'public static String APP_HASH = "([0-9a-f]{32})";'
require(len(re.findall(id_pattern, baseline)) == len(re.findall(hash_pattern, baseline)) == 1, 'Unexpected credential declarations')
demo = re.search(hash_pattern, baseline)[1]
require(re.fullmatch('[1-9][0-9]{0,9}', api_id) and 4 < int(api_id) < 2147483648, 'Invalid or missing APP_ID')
require(re.fullmatch('[0-9a-f]{32}', api_hash) and api_hash != demo, 'Invalid or placeholder APP_HASH')
expected = re.sub(id_pattern, 'public static int APP_ID = ' + api_id + ';', baseline)
expected = re.sub(hash_pattern, 'public static String APP_HASH = "' + api_hash + '";', expected)
for fragment in ['sendCode.api_id = BuildVars.APP_ID;', 'sendCode.api_hash = BuildVars.APP_HASH;',
                 'settings.allow_firebase = false;', 'phoneAttempt != attempt', 'error.text.startsWith("API_ID_")']:
    require(fragment in login, 'Unexpected sendCode implementation')
if sys.argv[1] == 'inject':
    path.write_text(expected)
    require(path.read_text() == expected, 'API configuration not written')
    print('Release API configuration validated')
elif sys.argv[1] == 'verify':
    require(path.read_text() == expected, 'API configuration changed')
    found = False
    with zipfile.ZipFile('candidate/app.apk') as apk:
        for name in apk.namelist():
            if name.endswith('.dex'):
                data = apk.read(name)
                require(demo.encode() not in data, 'Demo hash in APK')
                found |= api_hash.encode() in data
    require(found, 'Owner hash missing in APK')
    print('Owner hash present, demo hash absent')
else:
    raise SystemExit('Unknown mode')
