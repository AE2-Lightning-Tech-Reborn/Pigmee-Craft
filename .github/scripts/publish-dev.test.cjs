const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const publish = require('./publish-dev.cjs');

const sha = 'a'.repeat(40);
const previous = 'b'.repeat(40);
const names = ['pigmee-craft-dev.jar', 'SHA256SUMS', 'build-info.json'];

async function scenario({existing = true, fail, stale = false, changesDuringUpload = false,
                         immutable = false, corrupt = false} = {}) {
  const originalDirectory = process.cwd();
  const fixtures = path.resolve('.ci/publish-tests');
  fs.mkdirSync(fixtures, {recursive: true});
  const directory = fs.mkdtempSync(path.join(fixtures, 'case-'));
  process.chdir(directory);
  fs.mkdirSync('.ci/dev-release', {recursive: true});
  const data = Buffer.from('new development JAR');
  fs.writeFileSync('.ci/dev-release/pigmee-craft-dev.jar', data);
  fs.writeFileSync('.ci/dev-release/SHA256SUMS', 'checksum');
  fs.writeFileSync('.ci/dev-release/build-info.json', JSON.stringify({commit: sha,
    sha256: corrupt ? 'invalid' : crypto.createHash('sha256').update(data).digest('hex')}));
  fs.writeFileSync('.ci/dev-release/release-notes.md', 'new release notes');
  let release = existing ? {id: 1, name: 'old release', body: 'old notes', draft: false,
    prerelease: true, immutable} : null;
  let tag = existing ? previous : null;
  let branchReads = 0;
  let nextId = 10;
  let failed = false;
  const assets = new Map(existing ? names.map((name, index) => [index + 1, {id: index + 1, name}]) : []);
  const calls = [];
  const notFound = () => { throw Object.assign(new Error('Not found'), {status: 404}); };
  const api = (name, operation) => async (args) => {
    calls.push({name, args});
    if (!failed && fail?.(name, args)) { failed = true; throw new Error('Injected API failure'); }
    return {data: operation(args)};
  };
  const github = {rest: {git: {
    getRef: api('getRef', ({ref}) => {
      if (ref === 'heads/1.20') {
        branchReads++;
        return {object: {sha: stale || (changesDuringUpload && branchReads > 1) ? previous : sha}};
      }
      return tag ? {object: {sha: tag}} : notFound();
    }),
    updateRef: api('updateRef', (args) => { tag = args.sha; return {}; }),
    createRef: api('createRef', (args) => { tag = args.sha; return {}; }),
    deleteRef: api('deleteRef', () => { tag = null; return {}; }),
  }, repos: {
    getReleaseByTag: api('getReleaseByTag', () => release ? {...release} : notFound()),
    createRelease: api('createRelease', (args) => (release = {id: 1, ...args})),
    listReleaseAssets: api('listReleaseAssets', () => [...assets.values()].map(asset => ({...asset}))),
    uploadReleaseAsset: api('uploadReleaseAsset', (args) => {
      const asset = {id: nextId++, name: args.name}; assets.set(asset.id, asset); return {...asset};
    }),
    updateReleaseAsset: api('updateReleaseAsset', (args) => {
      assert(assets.has(args.asset_id));
      assert(![...assets.values()].some(asset => asset.id !== args.asset_id && asset.name === args.name));
      assets.get(args.asset_id).name = args.name;
      return {...assets.get(args.asset_id)};
    }),
    deleteReleaseAsset: api('deleteReleaseAsset', (args) => { assets.delete(args.asset_id); return {}; }),
    updateRelease: api('updateRelease', (args) => (release = {...release, ...args})),
    deleteRelease: api('deleteRelease', () => { release = null; assets.clear(); return {}; }),
  }}};
  github.paginate = async (method, args) => (await method(args)).data;
  const warnings = [];
  const summary = {addLink() { return this; }, async write() {}};
  let error;
  try {
    await publish({github, context: {repo: {owner: 'owner', repo: 'repo'}, sha, runId: 123},
      core: {notice() {}, warning(message) { warnings.push(message); }, summary}});
  } catch (failure) { error = failure; }
  finally {
    process.chdir(originalDirectory);
  }
  return {release, tag, assets: [...assets.values()], calls, error, warnings};
}

test('creates a prerelease with a fixed download asset and matching tag', async () => {
  const result = await scenario({existing: false});
  assert.ifError(result.error);
  assert.equal(result.tag, sha);
  assert.equal(result.release.draft, false);
  assert.equal(result.release.prerelease, true);
  assert.equal(result.release.make_latest, 'false');
  assert.equal(result.release.tag_name, 'dev-1.20.1');
  assert(result.calls.some(call => call.name === 'getRef' && call.args.ref === 'heads/1.20'));
  assert.deepEqual(result.assets.map(asset => asset.name).sort(), [...names].sort());
});

test('uploads all replacements before changing old download names', async () => {
  const result = await scenario();
  assert.ifError(result.error);
  const uploads = result.calls.filter(call => call.name === 'uploadReleaseAsset');
  const firstRename = result.calls.findIndex(call => call.name === 'updateReleaseAsset');
  assert.equal(uploads.length, 3);
  assert(result.calls.lastIndexOf(uploads.at(-1)) < firstRename);
  assert.equal(result.tag, sha);
  assert(result.assets.every(asset => asset.id >= 10));
  assert.deepEqual(result.assets.map(asset => asset.name).sort(), [...names].sort());
});

test('skips an obsolete build without mutating the release', async () => {
  const result = await scenario({stale: true});
  assert.ifError(result.error);
  assert.equal(result.calls.length, 1);
  assert.equal(result.tag, previous);
});

test('retains previous downloads when an upload fails', async () => {
  const result = await scenario({fail: (name, args) => name === 'uploadReleaseAsset' && args.name.startsWith('SHA256SUMS')});
  assert.match(result.error.message, /Injected/);
  assert.equal(result.tag, previous);
  assert(result.assets.every(asset => asset.id < 10));
  assert.deepEqual(result.assets.map(asset => asset.name).sort(), [...names].sort());
});

for (const phase of ['updateReleaseAsset', 'updateRef', 'updateRelease']) {
  test(`restores assets and tag after ${phase} fails`, async () => {
    const result = await scenario({fail: (name, args) => name === phase &&
      (phase !== 'updateReleaseAsset' || args.name === 'SHA256SUMS')});
    assert.match(result.error.message, /Injected/);
    assert.equal(result.tag, previous);
    assert.equal(result.release.body, 'old notes');
    assert(result.assets.every(asset => asset.id < 10));
    assert.deepEqual(result.assets.map(asset => asset.name).sort(), [...names].sort());
    assert.deepEqual(result.warnings, []);
  });
}

test('discards staged uploads when 1.20 advances during upload', async () => {
  const result = await scenario({changesDuringUpload: true});
  assert.match(result.error.message, /1\.20 changed/);
  assert.equal(result.tag, previous);
  assert(result.assets.every(asset => asset.id < 10));
});

test('removes an incomplete first release and its tag', async () => {
  const result = await scenario({existing: false, fail: name => name === 'updateRelease'});
  assert.match(result.error.message, /Injected/);
  assert.equal(result.release, null);
  assert.equal(result.tag, null);
  assert.equal(result.assets.length, 0);
});

test('rejects immutable releases before changing assets', async () => {
  const result = await scenario({immutable: true});
  assert.match(result.error.message, /must allow/);
  assert.equal(result.tag, previous);
  assert(!result.calls.some(call => call.name === 'uploadReleaseAsset'));
});

test('rejects a corrupt artifact before contacting GitHub', async () => {
  const result = await scenario({corrupt: true});
  assert.match(result.error.message, /checksum/);
  assert.equal(result.calls.length, 0);
});
