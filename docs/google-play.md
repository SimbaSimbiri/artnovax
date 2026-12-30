# Publishing ArtNovaX on Google Play

Checked against Google's help pages on 30 December 2026. The answers about data
describe version 1.0.0; check them again when the app starts to send anything new.

## 1. The account

- Create an **organization** account in the name of the foundation. Google
  [requires one for health apps](https://support.google.com/googleplay/android-developer/answer/13634885),
  and it needs a D-U-N-S number, which is free but can take up to 30 days.
- The rule about [12 testers for 14 days](https://support.google.com/googleplay/android-developer/answer/14151465)
  is written for new personal accounts.

## 2. The upload key (once)

The key proves that an update comes from ArtNovaX. It must never be in Git or in
a chat. Run this in PowerShell and choose a long password:

```powershell
New-Item -ItemType Directory -Force "$HOME\artnovax-key"; & "C:\Program Files\Java\jdk-17\bin\keytool.exe" -genkeypair -keystore "$HOME\artnovax-key\upload.keystore" -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Then create the file `keystore.properties` in the main folder of this project.
Git ignores it. Use forward slashes in the path:

```properties
storeFile=C:/Users/YOUR-NAME/artnovax-key/upload.keystore
storePassword=the password you chose
keyAlias=upload
```

Keep a copy of the key and the password in a safe place outside this computer.
In the Play Console, leave **Play App Signing** on. Google then keeps the key
that phones check, and can replace a lost upload key.

## 3. Every version

1. In `gradle/libs.versions.toml`, raise `app-versionCode` by 1, and change
   `app-versionName` when users should see a new number.
2. Build the bundle:

   ```powershell
   .\gradlew.bat :androidApp:bundleRelease
   ```

3. Upload `androidApp/build/outputs/bundle/release/androidApp-release.aab`.

Start with **internal testing**. It reaches up to 100 people you name, and does
not need the data safety form yet. Move to **closed testing** after that.

## 4. Questions in the Play Console

| Question | Answer |
|---|---|
| Privacy policy | https://artnovax.org/app/privacy |
| Ads | No |
| Target age | 18 and over |
| Sign-in needed | Yes. Give Google the email and password of a test account made only for this |
| Financial or government features | No |
| Account deletion | https://artnovax.org/app/delete-account |
| Health features | "Stress Management, Relaxation, Mental Acuity". Let a psychologist decide whether "Mental and Behavioral Health" applies too |
| Regulated medical device | No, unless a lawyer says otherwise |
| Content rating | Answer the questionnaire yourself. Mention that sessions can touch on difficult feelings |

### Data safety

All data is encrypted on the way, and users can delete it. Supabase, Railway and
Resend work for ArtNovaX, so sending data to them does not count as sharing.

| Data | Collected | Needed or optional | Purpose |
|---|---|---|---|
| Name | Yes | Needed | Account |
| Email address | Yes | Needed | Account, codes; news only when allowed |
| User IDs (account name) | Yes | Needed | Account |
| Other personal info (birth date) | Yes | Needed | Checking the age |
| Health info (moods, ratings, topics to avoid) | Yes | Optional | The user's journey; suggestions only when allowed |
| App interactions (started and finished sessions) | Yes | Needed | The user's journey, suggestions |
| Other user-generated content (final notes, reports) | Yes | Optional | The user's journey, correcting sessions |

Not collected: drawings and texts written in steps (they stay on the device),
location, contacts, photos, microphone, camera, advertising IDs.

**To clarify with the lawyer:** videos play in YouTube's own player, and only
after the user chooses to watch. YouTube then receives technical data.

## 5. Store listing

**Name:** ArtNovaX

**Short description** (80 characters at most):

> A calm place to draw, breathe and reflect, with guided creative sessions.

**Full description:**

> Slow down with a pen in your hand.
>
> ArtNovaX guides you through short creative sessions: breathing, drawing,
> colouring and writing. Each step tells you why it can help. There is no right
> or wrong, and you can stop at any time and continue later.
>
> • Guided sessions, from a few quiet lines to longer practices
> • A canvas made for fingers and pens, on phones and tablets
> • Note how you feel before and after, if you like
> • See your own journey
> • Gentle reminders, only if you want them
> • Works offline once a session is loaded
>
> Your drawings and what you write in the steps stay on your device, encrypted.
> There is no advertising, and we never sell your data.
>
> ArtNovaX is for people aged 18 to 30. Staff join by invitation.
>
> ArtNovaX is not a medical device and does not diagnose, treat, cure, or prevent
> any medical condition. Please talk to a doctor or another health professional
> for medical advice, diagnosis, or treatment. In an emergency in Kenya, call 999.

The sentence about the medical device is
[required by Google](https://support.google.com/googleplay/android-developer/answer/16679511).

**Pictures:** the icon is `androidApp/src/main/ic_launcher-playstore.png`. Still
needed: a banner of 1024 x 500 pixels and screenshots of a phone and a tablet.
