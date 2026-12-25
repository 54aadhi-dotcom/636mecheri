# 636mecheri v3.1 (packVersion = 8) — Rural Field Usability Scorecard
# 636mecheri கிராமப்புற களப் பரிசோதனை மதிப்பெண் அட்டை

**Tester Name / பரிசோதனையாளர்:** _______________________  **Date / தேதி:** _______________  
**Village / ஊர்:** _______________________  **Phone Model / போன் மாடல்:** Poco M4 Pro 4G / Budget 4G  
**Participant Profile / பயனர் வகை:** [ ] Non-Reader Elder (படிக்கத் தெரியாதவர்)  [ ] Loadman / Worker (தொழிலாளி)  [ ] Vegetable/Kirana Seller (கடைக்காரர்)  [ ] Hotel/Wholesale Buyer (மொத்த வியாபாரி)  
**Test Conditions / சூழல்:** [ ] Airplane Mode ON (100% ஆஃப்லைன்)  [ ] Bright Outdoor Sunlight (வெயில் வெளிச்சம்)  [ ] One-Handed Thumb Test (ஒரு கைப் பயன்பாடு)

---

## 5-Minute 6-Task Pass/Fail Scorecard (5 நிமிட 6-பணி சோதனை)

| Task # | Task (English & Tamil) | Target Time | Max Taps | Actual Time | Pass / Fail | Confusion Notes (எங்கே தயங்கினார்?) |
| :-: | :--- | :-: | :-: | :-: | :-: | :--- |
| **T1** | **Choose Tamil & Enter Without Login**<br>தமிழ் தேர்ந்தெடுத்து லாகின் இல்லாமல் உள்ளே செல்வது | **`< 5 sec`** | `2` | _____ sec | [ ] PASS<br>[ ] FAIL | |
| **T2** | **Buy 3 Vegetables + 1 Oil (Pictures or Voice `🎤`)**<br>படம் பார்த்து / குரல் மூலம் 3 காய்கறி + 1 எண்ணெய் சேர்ப்பது | **`< 45 sec`** | `<= 10` | _____ sec | [ ] PASS<br>[ ] FAIL | |
| **T3** | **Switch to Wholesale (`மொத்தம்`) & Check 25 kg Rice Bag Price**<br>மொத்த விற்பனைக்கு மாறி 25 கிலோ அரிசி மூட்டை விலை பார்ப்பது | **`< 10 sec`** | `3` | _____ sec | [ ] PASS<br>[ ] FAIL | |
| **T4** | **Remove 1 Wrong Item From Cart Without Panic (Use Confirm + Undo)**<br>கூடையில் தவறாகச் சேர்த்த 1 பொருளை பயமின்றி நீக்குவது / திரும்ப எடுப்பது | **`< 5 sec`** | `2` | _____ sec | [ ] PASS<br>[ ] FAIL | |
| **T5** | **Seller: Update Today's Tomato Price (`₹40`) & Show Shop QR**<br>கடைக்காரர்: தக்காளி விலையை ₹40 என மாற்றி கடை QR காட்டுவது | **`< 15 sec`** | `4` | _____ sec | [ ] PASS<br>[ ] FAIL | |
| **T6** | **Filter "No Maida" (`🌾 மைதா இல்லை`) Tiffin in 1 Tap**<br>மைதா இல்லாத டிபன் உணவுகளை 1 தட்டில் வடிகட்டுவது | **`< 5 sec`** | `1–2` | _____ sec | [ ] PASS<br>[ ] FAIL | |

---

## Automatic Failure Triggers (உடனடித் தோல்வி அறிகுறிகள் — Fix Before Release!)

- [ ] User tried to **pinch-zoom** text in outdoor sunlight (Font too small / contrast < 7:1).
- [ ] User froze for **`> 4 seconds`** staring at an icon without knowing what it does (Missing Tamil label).
- [ ] User accidentally deleted an item or closed the app trying to press Back (Navigation trap).
- [ ] User asked *"Do I need to pay / enter OTP / put my bank card?"* (Trust barrier — remove wording!).
- [ ] Voice button (`🎤 பேசு` / `🔊 கேள்`) failed or lagged > 1 second in Airplane Mode.

---

## Final Release Sign-Off Rule (வெளியீட்டு விதி)

- **Ship Ready (`✅ PASS`):** At least **5 out of 6 tasks PASS** across **3 real village testers** (1 elder non-reader + 1 daily buyer/worker + 1 small shop/farmer seller) in **100% Airplane Mode** under outdoor sunlight.
- **Total Score:** ______ / 6 Tasks Passed   |   **Verdict:** [ ] READY FOR APK RELEASE   [ ] NEEDS SIMPLIFICATION
