# MOLVI CNC — Sheet-Metal CNC Cutting Billing System

MOLVI CNC ek native Android billing system hai jo Kotlin, Jetpack Compose (Material 3), MVVM, Google Sign-In (Credential Manager + Firebase Auth), Cloud Firestore, aur Firebase AI Logic (Gemini Flash + App Check) par mabni hai.

---

## 1. AI Studio Preview Environment Aur Two-Flavor APK Ki Haqeeqat (Zaroori Wazahat)

AI Studio ke cloud build container ke guidelines mein `app/build.gradle.kts` ke andar `productFlavors` add karne aur APK output path badalne ki ijazat nahi hoti, aur container ke andar APKs ko `MOLVI-CNC.zip` mein pack kar ke direct download ke liye nahi rakha ja sakta.

Is liye:
1. **AI Studio Live Preview App:** Is waqt single APK (`applicationId = "com.aistudio.molvicnc.k7m4xp"`) build hoti hai. Is mein User App aur Moderator Portal dono shamil hain, lekin **server-side Firestore Security Rules** (`firestore.rules`) aur **verified Gmail RBAC** (`Owner / Manager / Viewer / User`) ke zariye aam user kisi bhi Moderator feature ya data tak rasai hasil nahi kar sakta.
2. **Do Alag APKs (`com.molvicnc.user` aur `com.molvicnc.moderator`) + `MOLVI-CNC.zip`:** GitHub par project export kar ke is repo mein mojood GitHub Actions workflow (`.github/workflows/molvi-cnc-release.yml`) chalayein. Yeh workflow User aur Moderator flavor alag source sets mein build karta hai (taake Moderator code User APK mein bilkul shamil na ho), dono ko ek hi signing key aur ek hi Firebase project se sign karta hai, aur `MOLVI-CNC.zip` artifact tayyar karta hai jis mein:
   - `molvi-cnc-user.apk`
   - `molvi-cnc-moderator.apk`
   - Mukammal source code
   - `firestore.rules`
   - `README.md`
   shamil hote hain.

---

## 2. Khasoosi Features

### User App
- **Hero aur Kaise Kaam Karta Hai:** MOLVI CNC branding, foran *"Bill Banayein"* aur *"Mera Dashboard"* buttons, aur saaf Roman Urdu guidance.
- **Step 1 (Aap ki maloomat):** Naam*, Mobile*, Date (calendar picker ke sath).
- **Step 2 (Maal ki tafseel):**
  - **Upload Photo (Auto-Fill):** Camera aur Multi-Select Photo Picker Gallery.
  - Gemini Flash (Firebase AI Logic + App Check) har tasveer se strict JSON `{designNo, height, length, gauge, qty}` nikalta hai. Maslan `"F # 11855"` aur `"13x38x16g"` se Design No `11855`, Height `13`, Length `38`, Gauge `16` fill hota hai. Ek label ke neeche rakhi stacked sheets ek hi item shumar hoti hain.
  - Manual item cards hamesha nazar aate hain; pehla result khali Item 1 mein aur baqi naye Item 2, 3 mein khud add hote hain (user ka bhara hua data overwrite nahi hota).
  - Har photo par thumbnail (tap kar ke zoom, retake, remove) aur **"Size check kar lein"** note dikhta hai. Internet na ho ya AI fail ho to photo mehfooz rehti hai aur user khud size likh sakta hai.
- **Step 3 (Advance aur bill) & Hisab:**
  - `FT = Height × Length ÷ 144`
  - `T.FIT = FT × Q`
  - `Total = T.FIT × Rate`
  - `Balance = Total − Advance`
  - Gauge hisab mein kabhi istemal nahi hota. Manfi (negative) numbers aur `Advance > Total` par fori rok hoti hai.
- **Bill Export:** Print / Android PrintManager, PDF Invoice generation, WhatsApp Share, aur *"Naya Bill"*.
- **Offline Autosave & Sync:** Har tabdeeli par autosave (`Save ho raha hai` / `Save ho gaya` / `Offline`). Transactional unique numbers (`INV-0001`); offline drafts ko online aate hi pakka number mil jata hai. Logout se pehle pending data sync check hota hai.
- **Mera Dashboard:** Apne bills search karein, tareekh se filter karein, kholein, edit karein, confirm kar ke delete karein, ya reprint karein.

### Moderator Portal (Owner / Manager / Viewer)
- Sirf Owner Gmail (`student1122567@gmail.com`) aur Owner ke approve kiye hue Staff (`Manager` / `Viewer`) hi dakhil ho sakte hain.
- **Biometric App Lock:** Moderator Portal mein Fingerprint / Device Lock ki sahulat mojood hai.
- **Dashboard:** Aaj, hafta aur mahine ki sales, bill count, wasool advance, baaqi balance, kul T.FIT, interactive charts aur recent activity.
- **Tamam Bills & Recycle Bin:** Search, filters, edit, payment status (`Paid / Partial / Unpaid`) aur payment recording, order status (`Naya / Cutting / Tayyar / Deliver`), soft delete to Recycle Bin aur Restore (Owner permanent delete bhi kar sakta hai).
- **Customers Ledger:** Har customer ke bills, kul raqam, advance aur baaqi balance ki tafseel.
- **Users Management:** Staff access requests approve/block karein aur Roles (`Owner`, `Manager`, `Viewer`, `User`) tabdeel karein.
- **Live App Control:** App ka naam, logo URL, hero text, buttons, footer shop details, PDF bill header/footer/terms, currency, default rate, gauges aur har gauge ka rate, section visibility, colors (hex), announcement banner, maintenance mode aur AI model live Firestore (`settings/public`) se badlein — **Save**, **Reset to Default** aur **Live Preview** buttons ke sath.
- **Reports & Audit Log:** Tareekh ki range chunein aur **PDF** ya **CSV** report export karein. Tamam moderator actions immutable `audit_logs` mein darj hote hain.

---

## 3. Firebase Setup (Click-by-Click Manual Steps Jab Export / Apni Key Par Chalayein)

AI Studio ke andar yeh project pehle se Firebase (`gen-lang-client-0201862697`) aur `firestore.rules` ke sath jur chuka hai. Agar aap project ko GitHub par export kar ke apni release keystore ya do alag package names (`com.molvicnc.user` & `com.molvicnc.moderator`) ke sath chalayein, to yeh steps karein:

1. **Firebase Console** (https://console.firebase.google.com) par apna project kholein: `gen-lang-client-0201862697`.
2. **Authentication → Sign-in method:**
   - **Google** provider ko **Enable** karein aur support email chunein.
3. **Project Settings → Your apps → Add app (Android):**
   - Pehli app add karein: Package name `com.molvicnc.user`.
   - Doosri app add karein: Package name `com.molvicnc.moderator`.
   - Apne upload keystore ka **SHA-1** aur **SHA-256** (`keytool -list -v -keystore my-upload-key.jks`) dono apps mein add karein, warna Google Sign-In kaam nahi karega.
   - Naya `google-services.json` download kar ke `app/google-services.json` mein rakhein.
4. **Firestore Database:**
   - Database ID `ai-studio-android-molvicnc-42cf8934-2a99-4c42-9baa-77929c795e15` mojood hai.
   - `firestore.rules` deploy karein (`firebase deploy --only firestore:rules`).
   - Zaroori index (collectionGroup `invoices`) agar Console link maange to ek click se create karein.
5. **Firebase App Check:**
   - **App Check → Apps** mein ja kar dono Android apps ke liye **Play Integrity** (release ke liye) aur **Debug** provider (testing ke liye) register karein.
6. **Owner Gmail Tabdeel Karna (Agar zaroorat ho):**
   - `app/build.gradle.kts` mein `OWNER_EMAIL` aur `firestore.rules` mein `isBootstrappedOwner()` ki email update kar ke rules dubara deploy karein.

---

## 4. Tests Kaise Chalayein

- **Unit & Robolectric Compose Tests:**
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
- **Firestore Security Rules Tests (Emulator):**
  ```bash
  firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
  ```

---

## 5. `MOLVI-CNC.zip` Banane Ka Tareeqa (GitHub Actions)

1. Project ko GitHub repository mein push karein.
2. Repository **Settings → Secrets and variables → Actions** mein yeh secrets add karein (optional agar release keystore se sign karna ho):
   - `KEYSTORE_BASE64`: upload keystore ki base64 string
   - `STORE_PASSWORD`: keystore password
   - `KEY_ALIAS`: key alias (maslan `upload`)
   - `KEY_PASSWORD`: key password
   - `GOOGLE_SERVICES_JSON`: multi-app `google-services.json` (jis mein `com.molvicnc.user` aur `com.molvicnc.moderator` shamil hon)
3. GitHub par **Actions → Build MOLVI-CNC Dual APKs & ZIP → Run workflow** chalayein.
4. Workflow mukammal hone par **Artifacts** se **`MOLVI-CNC.zip`** download kar lein.
