const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');

// Upload replacements first and retain the old assets until the update commits.
module.exports = async function publish({github, context, core}) {
  const repo = context.repo;
  const tag = 'dev-1.20.1';
  const directory = '.ci/dev-release';
  const info = JSON.parse(fs.readFileSync(path.join(directory, 'build-info.json'), 'utf8'));
  if (info.commit !== context.sha) throw new Error('Artifact commit does not match workflow commit');
  const digest = crypto.createHash('sha256')
    .update(fs.readFileSync(path.join(directory, 'pigmee-craft-dev.jar'))).digest('hex');
  if (digest !== info.sha256) throw new Error('Development JAR checksum mismatch');
  const isCurrent = async () => (await github.rest.git.getRef({...repo, ref: 'heads/1.20'}))
    .data.object.sha === context.sha;
  if (!await isCurrent()) {
    core.notice('Skipping publication: 1.20 has a newer commit.');
    return;
  }
  const optional = async (operation) => {
    try { return (await operation()).data; }
    catch (error) { if (error.status === 404) return null; throw error; }
  };
  let release = await optional(() => github.rest.repos.getReleaseByTag({...repo, tag}));
  if (release?.immutable) throw new Error('The dev release must allow tag and asset updates');
  const oldTag = await optional(() => github.rest.git.getRef({...repo, ref: `tags/${tag}`}));
  const createdRelease = !release;
  const oldRelease = release;
  const uploaded = [];
  const renamed = [];
  let tagChanged = false;
  try {
    if (!release) {
      release = (await github.rest.repos.createRelease({...repo, tag_name: tag,
        target_commitish: context.sha, name: 'Development build', draft: true,
        prerelease: true, make_latest: 'false'})).data;
    }
    const assets = await github.paginate(github.rest.repos.listReleaseAssets,
      {...repo, release_id: release.id, per_page: 100});
    const suffix = `${context.runId}-${process.env.GITHUB_RUN_ATTEMPT}`;
    for (const name of ['pigmee-craft-dev.jar', 'SHA256SUMS', 'build-info.json']) {
      const data = fs.readFileSync(path.join(directory, name));
      const asset = (await github.rest.repos.uploadReleaseAsset({...repo,
        release_id: release.id, name: `${name}.pending-${suffix}`, data,
        headers: {'content-type': 'application/octet-stream', 'content-length': data.length}})).data;
      uploaded.push({id: asset.id, name});
    }
    if (!await isCurrent()) throw new Error('1.20 changed while preparing the release; retaining previous build');
    for (const asset of uploaded) {
      const old = assets.find(candidate => candidate.name === asset.name);
      if (old) {
        await github.rest.repos.updateReleaseAsset({...repo, asset_id: old.id,
          name: `${old.name}.previous-${suffix}`});
        renamed.push(old);
      }
      await github.rest.repos.updateReleaseAsset({...repo, asset_id: asset.id, name: asset.name});
    }
    if (oldTag) {
      await github.rest.git.updateRef({...repo, ref: `tags/${tag}`, sha: context.sha, force: true});
    } else {
      const ref = await optional(() => github.rest.git.getRef({...repo, ref: `tags/${tag}`}));
      if (ref) await github.rest.git.updateRef({...repo, ref: `tags/${tag}`, sha: context.sha, force: true});
      else await github.rest.git.createRef({...repo, ref: `refs/tags/${tag}`, sha: context.sha});
    }
    tagChanged = true;
    await github.rest.repos.updateRelease({...repo, release_id: release.id,
      name: 'Development build', body: fs.readFileSync(path.join(directory, 'release-notes.md'), 'utf8'),
      draft: false, prerelease: true, make_latest: 'false'});
  } catch (error) {
    // Restore old names/tag on ordinary API failures; new pushes never cancel this job.
    const restore = async (operation) => {
      try { await operation(); } catch (rollbackError) { core.warning(`Rollback failed: ${rollbackError.message}`); }
    };
    for (const asset of uploaded) {
      await restore(() => github.rest.repos.deleteReleaseAsset({...repo, asset_id: asset.id}));
    }
    for (const asset of renamed) {
      await restore(() => github.rest.repos.updateReleaseAsset({...repo, asset_id: asset.id, name: asset.name}));
    }
    if (createdRelease && release) {
      await restore(() => github.rest.repos.deleteRelease({...repo, release_id: release.id}));
    } else if (oldRelease) {
      await restore(() => github.rest.repos.updateRelease({...repo, release_id: oldRelease.id,
        name: oldRelease.name, body: oldRelease.body, draft: oldRelease.draft,
        prerelease: oldRelease.prerelease, make_latest: 'false'}));
    }
    if (tagChanged || createdRelease) {
      if (oldTag) await restore(() => github.rest.git.updateRef({...repo, ref: `tags/${tag}`, sha: oldTag.object.sha, force: true}));
      else await restore(() => github.rest.git.deleteRef({...repo, ref: `tags/${tag}`}));
    }
    throw error;
  }
  for (const asset of renamed) {
    try { await github.rest.repos.deleteReleaseAsset({...repo, asset_id: asset.id}); }
    catch (error) { core.warning(`Could not remove previous asset ${asset.id}: ${error.message}`); }
  }
  await core.summary.addLink('Download latest development JAR',
    `https://github.com/${repo.owner}/${repo.repo}/releases/download/${tag}/pigmee-craft-dev.jar`).write();
};
