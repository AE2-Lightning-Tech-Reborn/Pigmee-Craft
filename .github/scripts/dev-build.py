"""Prepare pinned build APIs and validate the distributable development JAR."""

import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import tomllib
from urllib.request import urlopen
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[2]


def properties(root):
    return dict(line.strip().split('=', 1) for line in
                (root / 'gradle.properties').read_text(encoding='utf-8').splitlines()
                if '=' in line and not line.lstrip().startswith('#'))


def metadata():
    props = properties(ROOT)
    sha = os.environ['GITHUB_SHA']
    if not re.fullmatch(r'[0-9a-f]{40}', sha):
        raise ValueError('Invalid build commit')
    run = os.environ['GITHUB_RUN_NUMBER']
    attempt = os.environ['GITHUB_RUN_ATTEMPT']
    if not run.isdigit() or not attempt.isdigit():
        raise ValueError('Invalid workflow run number or attempt')
    version = f"{props['mod_version']}-dev.{run}.{attempt}.{sha[:7]}"
    with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as output:
        for key, value in {'version': version, 'lt_version': props['lt_version'],
                           'thunderbolt_version': props['thunderbolt_version']}.items():
            output.write(f'{key}={value}\n')


def dependencies():
    props = properties(ROOT)
    upstream = ROOT / '.ci/lightning-tech'
    upstream_props = properties(upstream)
    if upstream_props['mod_version'] != props['lt_version']:
        raise ValueError('Pinned Lightning Tech commit does not match lt_version')
    version = props['thunderbolt_version']
    if upstream_props['thunderbolt_version'] != version:
        raise ValueError('Lightning Tech and Pigmee Craft require different Thunderbolt versions')
    filename = f'thunderbolt-{version}.jar'
    url = ('https://github.com/AE2-Lightning-Tech-Reborn/Thunderbolt-Core-Reborn/'
           f'releases/download/{version}/{filename}')
    with urlopen(url, timeout=120) as response:
        data = response.read()
    if hashlib.sha256(data).hexdigest() != os.environ['THUNDERBOLT_SHA256']:
        raise ValueError('Thunderbolt SHA-256 verification failed')
    download = ROOT / '.ci/dependencies' / filename
    download.parent.mkdir(parents=True, exist_ok=True)
    download.write_bytes(data)
    with ZipFile(download) as jar:
        mods = tomllib.loads(jar.read('META-INF/neoforge.mods.toml').decode('utf-8'))['mods']
        if not any(mod['modId'] == 'thunderbolt' and mod['version'] == version for mod in mods):
            raise ValueError('Unexpected Thunderbolt mod ID or version')
    artifact = upstream_props['thunderbolt_artifact_id']
    repo = upstream / 'release-dependencies/maven/com/moakiee/thunderbolt' / artifact / version
    repo.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(download, repo / f'{artifact}-{version}.jar')
    (repo / f'{artifact}-{version}.pom').write_text(
        '<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>'
        f'<groupId>com.moakiee.thunderbolt</groupId><artifactId>{artifact}</artifactId>'
        f'<version>{version}</version></project>\n', encoding='utf-8')
    print(f'Verified {filename}; Lightning Tech source version {props["lt_version"]}')


def package():
    version = os.environ['DEV_VERSION']
    source = ROOT / 'build/libs' / f'pigmee-craft-{version}.jar'
    with ZipFile(source) as jar:
        names = jar.namelist()
        mods = tomllib.loads(jar.read('META-INF/neoforge.mods.toml').decode('utf-8'))['mods']
        if not any(mod['modId'] == 'pigmeecraft' and mod['version'] == version for mod in mods):
            raise ValueError('Unexpected Pigmee Craft version in development JAR')
        for entry in ('com/moakiee/pigmeecraft/PigmeeCraft.class',
                      'pigmeecraft-migration.json',
                      'META-INF/LICENSE', 'META-INF/THIRD_PARTY_NOTICES.md'):
            if entry not in names:
                raise ValueError(f'Missing required JAR entry: {entry}')
        if any(name.startswith(('com/moakiee/pigmeecraft/debug/',
                                'com/moakiee/pigmeecraft/command/Ae2ltDevCommands', 'com/moakiee/ae2lt/',
                                'com/moakiee/thunderbolt/')) for name in names):
            raise ValueError('Development probes or optional dependencies are bundled in the JAR')
    destination = ROOT / '.ci/dev-release'
    destination.mkdir(parents=True, exist_ok=True)
    jar = destination / 'pigmee-craft-dev.jar'
    shutil.copyfile(source, jar)
    checksum = hashlib.sha256(jar.read_bytes()).hexdigest()
    (destination / 'SHA256SUMS').write_text(f'{checksum}  {jar.name}\n', encoding='utf-8')
    repository = os.environ['GITHUB_REPOSITORY']
    sha = os.environ['GITHUB_SHA']
    info = {'version': version, 'commit': sha,
            'built_at': datetime.now(timezone.utc).isoformat(),
            'run_url': f'https://github.com/{repository}/actions/runs/{os.environ["GITHUB_RUN_ID"]}',
            'minecraft': properties(ROOT)['minecraft_version'], 'loader': 'NeoForge',
            'lightning_tech_commit': os.environ['LT_COMMIT'], 'sha256': checksum}
    (destination / 'build-info.json').write_text(json.dumps(info, indent=2) + '\n', encoding='utf-8')
    notes = (f'Latest successful development build from `alpha`.\n\n'
             f'- Version: `{version}`\n- Minecraft: {info["minecraft"]} / NeoForge\n'
             f'- Commit: [{sha[:7]}](https://github.com/{repository}/commit/{sha})\n'
             f'- Built at: {info["built_at"]}\n- [Build and tests]({info["run_url"]})\n\n'
             'Download `pigmee-craft-dev.jar` and replace the previous Pigmee Craft JAR in `mods`. '
             'AE2, Lightning Tech and Thunderbolt are optional integrations and are not bundled.\n\n'
             'Development builds may contain unfinished changes. Back up worlds before updating.\n')
    (destination / 'release-notes.md').write_text(notes, encoding='utf-8')
    print(f'Validated {jar.name}: {version} ({checksum})')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command', choices=('metadata', 'dependencies', 'package'))
    command = parser.parse_args().command
    {'metadata': metadata, 'dependencies': dependencies, 'package': package}[command]()
