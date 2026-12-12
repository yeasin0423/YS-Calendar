# YS Calendar as a preinstalled product app

Three files in `sysconfig/`, the same three LineageOS ships for Etar, rewritten
for `com.ys.calendar`. Copy them to `/product/etc/sysconfig/` on the image.

| File | Etar has it | Needed here | Why |
|---|---|---|---|
| `initial-package-stopped-states-com.ys.calendar.xml` | yes | **yes** | Android 14+ starts a never-launched preinstalled app in the *stopped* state, and a stopped package gets no broadcasts — no `BOOT_COMPLETED` for the icon swap and the reminder re-arm |
| `com.ys.calendar.allowlist.xml` | yes | **your call** | battery exemption: reminders are not deferred in Doze. Correctness does not depend on it, only punctuality |
| `preinstalled-packages-com.ys.calendar.xml` | yes | **check your whitelist mode first** | see below — on an enforcing device a package with no entry is not installed for new users at all |

All three are read by `SystemConfig` from every `*.xml` in
`/system/etc/sysconfig`, `/system/product/etc/sysconfig`,
`/system/system_ext/etc/sysconfig` and `/vendor/etc/sysconfig`. The file names
are convention, not API — but keeping the Etar names makes the diff obvious.

They are independent: take one, two or three. They can also be merged into a
single file, since one `<config>` root may hold all three elements.

### The user-type file depends on one framework value

`config_userTypePackageWhitelistMode` (in
`frameworks/base/core/res/res/values/config.xml`) decides what happens to a
system package that has **no** `install-in-user-type` entry:

| Value | Behaviour for an unlisted package |
|---|---|
| `0` | install it — every user type, CLONE included |
| `1` | **do not install it at all** for new users |
| `4` / `5` | treat it as allowlisted for everything |

Stock AOSP is permissive, and that is the case where the file is merely tidy.
If your device sets the enforce bit, the file is **mandatory** — without it the
app is in `/product/app/` and never appears for anyone. One grep tells you:

```sh
grep -r config_userTypePackageWhitelistMode device/ vendor/ frameworks/base/core/res/res/values/config.xml
```

## Installing the app

`Android.bp` in the device tree:

```bp
android_app_import {
    name: "YS-Calendar",
    apk: "proprietary/app/YS-Calendar/YS-Calendar.apk",
    presigned: true,          // signed with your key, not the platform key
    dex_preopt: {
        enabled: false,       // 217 activity-aliases; preopting them is not worth the build time
    },
    product_specific: true,   // -> /product/app/YS-Calendar/
    overrides: ["Etar"],      // same package slot as the app it replaces
}
```

`device.mk`:

```make
PRODUCT_PACKAGES += YS-Calendar

PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/sysconfig/initial-package-stopped-states-com.ys.calendar.xml:$(TARGET_COPY_OUT_PRODUCT)/etc/sysconfig/initial-package-stopped-states-com.ys.calendar.xml \
    $(LOCAL_PATH)/sysconfig/com.ys.calendar.allowlist.xml:$(TARGET_COPY_OUT_PRODUCT)/etc/sysconfig/com.ys.calendar.allowlist.xml \
    $(LOCAL_PATH)/sysconfig/preinstalled-packages-com.ys.calendar.xml:$(TARGET_COPY_OUT_PRODUCT)/etc/sysconfig/preinstalled-packages-com.ys.calendar.xml
```

Or, if the device tree is `Android.bp` only, three `prebuilt_etc` modules:

```bp
prebuilt_etc {
    name: "ys-calendar-sysconfig-allowlist",
    src: "sysconfig/com.ys.calendar.allowlist.xml",
    filename_from_src: true,
    sub_dir: "sysconfig",
    product_specific: true,
}
```

## Removing Etar

- drop `Etar` from `PRODUCT_PACKAGES`
- delete `/system/product/app/etar/`
- delete its three files from `/system/product/etc/sysconfig/` — they are keyed
  by package name, so they become dead entries rather than errors, but there is
  no reason to keep them

Nothing else references Etar: the Calendar Provider
(`com.android.providers.calendar`) is a separate package and stays.

## What is *not* needed

**No `privapp-permissions-com.ys.calendar.xml`.** That file is only required for
apps in `/system/.../priv-app` that request `signature|privileged` permissions.
This app is in `app/`, and every permission it declares is normal or runtime:

```
READ_CALENDAR, WRITE_CALENDAR, POST_NOTIFICATIONS   dangerous, granted in-app
GET_ACCOUNTS                                        dangerous, granted in-app
RECEIVE_BOOT_COMPLETED, WAKE_LOCK, VIBRATE          normal
READ_SYNC_SETTINGS, WRITE_SYNC_SETTINGS             normal
SCHEDULE_EXACT_ALARM, USE_EXACT_ALARM               normal
```

If you ever move it to `priv-app/`, it still needs no allowlist — none of those
are privileged.

## Verifying on the device

```sh
# the package is not in the stopped state (needs a reboot after flashing)
adb shell dumpsys package com.ys.calendar | grep -i stopped

# the power exemption was read
adb shell dumpsys deviceidle whitelist | grep com.ys.calendar

# installed for the users you expect, and not for the clone profile
adb shell pm list users
adb shell pm list packages --user 0 | grep com.ys.calendar
```

The real test for the first file is a reboot without opening the app: the
launcher icon must show today's date, not the date the APK was built.
