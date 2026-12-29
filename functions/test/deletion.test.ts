import {handleDeleteAccount} from '../src/deletion';

describe('account deletion', () => {
  it('requires sign-in and App Check', async () => {
    await expect(handleDeleteAccount({auth: null, app: {appId: 'app-1'}})).rejects.toMatchObject({
      code: 'unauthenticated',
    });
    await expect(
      handleDeleteAccount({auth: {uid: 'user-1'}, app: null}),
    ).rejects.toMatchObject({code: 'permission-denied'});
  });
});
