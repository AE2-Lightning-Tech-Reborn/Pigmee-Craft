import hashlib
import importlib.util
import io
import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
from zipfile import ZipFile


spec = importlib.util.spec_from_file_location('dev_build', Path(__file__).with_name('dev-build.py'))
dev_build = importlib.util.module_from_spec(spec)
spec.loader.exec_module(dev_build)


class DevBuildTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        (self.root / 'gradle.properties').write_text(
            'minecraft_version=1.20.1\nmod_version=1.0.0-alpha.11\n'
            'lt_version=2.1.4\nthunderbolt_version=2.0.5\n', encoding='utf-8')
        self.root_patch = patch.object(dev_build, 'ROOT', self.root)
        self.root_patch.start()
        self.addCleanup(self.root_patch.stop)
        self.environment = patch.dict(os.environ, {
            'DEV_VERSION': '1.0.0-alpha.11', 'GITHUB_SHA': 'a' * 40,
            'GITHUB_REPOSITORY': 'owner/repo', 'GITHUB_RUN_ID': '123',
            'GITHUB_RUN_NUMBER': '12', 'GITHUB_RUN_ATTEMPT': '2',
            'GITHUB_OUTPUT': str(self.root / 'outputs'),
        })
        self.environment.start()
        self.addCleanup(self.environment.stop)

    def release(self, version='1.0.0-alpha.11', extra=None):
        destination = self.root / 'build/libs/pigmee-craft-forge-1.20.1-1.0.0-alpha.11.jar'
        destination.parent.mkdir(parents=True, exist_ok=True)
        with ZipFile(destination, 'w') as archive:
            archive.writestr('META-INF/mods.toml', f'[[mods]]\nmodId="pigmeecraft"\nversion="{version}"\n')
            for name in ('com/moakiee/pigmeecraft/PigmeeCraft.class', 'pigmeecraft-migration.json',
                         'META-INF/LICENSE', 'META-INF/THIRD_PARTY_NOTICES.md'):
                archive.writestr(name, 'fixture')
            if extra:
                archive.writestr(extra, 'fixture')
        return destination

    def test_packages_forge_filename_and_metadata(self):
        source = self.release()
        dev_build.package()
        destination = self.root / '.ci/dev-release'
        packaged = destination / 'pigmee-craft-dev.jar'
        self.assertEqual(source.read_bytes(), packaged.read_bytes())
        info = json.loads((destination / 'build-info.json').read_text())
        self.assertEqual('Forge', info['loader'])
        self.assertEqual('1.20', info['branch'])
        self.assertEqual(hashlib.sha256(packaged.read_bytes()).hexdigest(), info['sha256'])

    def test_rejects_mismatched_release_version(self):
        self.release(version='another-version')
        with self.assertRaisesRegex(ValueError, 'Unexpected Pigmee Craft version'):
            dev_build.package()

    def test_rejects_development_probe_in_release(self):
        self.release(extra='com/moakiee/pigmeecraft/debug/PigmeeStationClientProbe.class')
        with self.assertRaisesRegex(ValueError, 'Development probes'):
            dev_build.package()

    def test_downloads_both_forge_apis_with_matching_metadata_and_checksums(self):
        artifacts = {}
        for mod_id, version in [('ae2lt', '2.1.4'), ('thunderbolt', '2.0.5')]:
            content = io.BytesIO()
            with ZipFile(content, 'w') as archive:
                archive.writestr('META-INF/mods.toml', f'[[mods]]\nmodId="{mod_id}"\nversion="{version}"\n')
            artifacts[mod_id] = content.getvalue()
        checksums = {'LIGHTNING_TECH_SHA256': hashlib.sha256(artifacts['ae2lt']).hexdigest(),
                     'THUNDERBOLT_SHA256': hashlib.sha256(artifacts['thunderbolt']).hexdigest()}
        responses = [io.BytesIO(artifacts['ae2lt']), io.BytesIO(artifacts['thunderbolt'])]
        with patch.dict(os.environ, checksums), patch.object(dev_build, 'urlopen', side_effect=responses) as download:
            dev_build.dependencies()
        urls = [call.args[0] for call in download.call_args_list]
        self.assertIn('/1.20.1-2.1.4/ae2lt-forge-1.20.1-2.1.4.jar', urls[0])
        self.assertIn('/1.20.1-2.0.5/thunderbolt-forge-1.20.1-2.0.5.jar', urls[1])
        for mod_id, version in [('ae2lt', '2.1.4'), ('thunderbolt', '2.0.5')]:
            target = self.root / '.ci/dependencies' / f'{mod_id}-forge-1.20.1-{version}.jar'
            self.assertEqual(artifacts[mod_id], target.read_bytes())

    def test_rejects_dependency_checksum_mismatch(self):
        with patch.dict(os.environ, {'LIGHTNING_TECH_SHA256': 'invalid'}), \
                patch.object(dev_build, 'urlopen', return_value=io.BytesIO(b'invalid dependency')):
            with self.assertRaisesRegex(ValueError, 'SHA-256 verification failed'):
                dev_build.dependencies()

    def test_emits_development_version(self):
        dev_build.metadata()
        self.assertIn('version=1.0.0-alpha.11-dev.12.2.aaaaaaa\n', (self.root / 'outputs').read_text())


if __name__ == '__main__':
    unittest.main()
