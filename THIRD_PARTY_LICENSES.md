# Third-Party Dependencies & Design Asset Licenses

GeoPulse uses actively maintained, reputable open-source libraries and vector/typography assets. All network, cryptography, persistence, UI, and testing dependencies used in this project are documented below with their Maven coordinates or asset source, version, upstream repository, and license.

## Android, Jetpack & Architecture

| Library | Version | Coordinates | License | Repository |
| :--- | :--- | :--- | :--- | :--- |
| AndroidX Core KTX | 1.18.0 | `androidx.core:core-ktx` | Apache-2.0 | https://github.com/androidx/androidx |
| AndroidX SplashScreen | 1.2.0 | `androidx.core:core-splashscreen` | Apache-2.0 | https://github.com/androidx/androidx |
| AndroidX Activity Compose | 1.13.0 | `androidx.activity:activity-compose` | Apache-2.0 | https://github.com/androidx/androidx |
| Jetpack Compose BOM & Material 3 | 2026.03.01 | `androidx.compose:compose-bom`, `androidx.compose.material3:material3` | Apache-2.0 | https://github.com/androidx/androidx |
| AndroidX Lifecycle (Runtime, ViewModel, Service, Nav3) | 2.10.0 | `androidx.lifecycle:*` | Apache-2.0 | https://github.com/androidx/androidx |
| AndroidX Navigation 3 | 1.0.1 | `androidx.navigation3:navigation3-runtime`, `navigation3-ui` | Apache-2.0 | https://github.com/androidx/androidx |
| Dagger Hilt & AndroidX Hilt | 2.61 / 1.3.0 | `com.google.dagger:hilt-android`, `androidx.hilt:*` | Apache-2.0 | https://github.com/google/dagger |
| AndroidX Room | 2.8.5 | `androidx.room:room-runtime`, `room-ktx`, `room-compiler` | Apache-2.0 | https://github.com/androidx/androidx |
| AndroidX DataStore Preferences | 1.3.0 | `androidx.datastore:datastore-preferences` | Apache-2.0 | https://github.com/androidx/androidx |
| AndroidX WorkManager | 2.12.0 | `androidx.work:work-runtime-ktx` | Apache-2.0 | https://github.com/androidx/androidx |

## Location, Maps, Security & Networking

| Library | Version | Coordinates | License | Repository |
| :--- | :--- | :--- | :--- | :--- |
| Google Tink Android | 1.20.0 | `com.google.crypto.tink:tink-android` | Apache-2.0 | https://github.com/tink-crypto/tink-java |
| Google Play Services Location | 21.3.0 | `com.google.android.gms:play-services-location` | Android SDK / Google APIs ToS | https://developers.google.com/android/guides/setup |
| Google Play Services Maps | 19.0.0 | `com.google.android.gms:play-services-maps` | Android SDK / Google APIs ToS | https://developers.google.com/maps/documentation/android-sdk |
| Maps Compose | 6.4.1 | `com.google.maps.android:maps-compose` | Apache-2.0 | https://github.com/googlemaps/android-maps-compose |
| Kotlin Coroutines (Android & Play Services) | 1.10.2 | `org.jetbrains.kotlinx:kotlinx-coroutines-*` | Apache-2.0 | https://github.com/Kotlin/kotlinx.coroutines |
| Kotlinx Serialization JSON | 1.8.0 | `org.jetbrains.kotlinx:kotlinx-serialization-json` | Apache-2.0 | https://github.com/Kotlin/kotlinx.serialization |
| Retrofit & Kotlinx Serialization Converter | 2.11.0 | `com.squareup.retrofit2:retrofit`, `converter-kotlinx-serialization` | Apache-2.0 | https://github.com/square/retrofit |
| OkHttp & Logging Interceptor | 4.12.0 | `com.squareup.okhttp3:okhttp`, `logging-interceptor` | Apache-2.0 | https://github.com/square/okhttp |
| Eclipse Paho MQTTv3 Client | 1.2.5 | `org.eclipse.paho:org.eclipse.paho.client.mqttv3` | EPL-2.0 / EDL-1.0 | https://github.com/eclipse/paho.mqtt.java |
| Jakarta Mail API | 2.1.3 | `jakarta.mail:jakarta.mail-api` | EPL-2.0 / GPL-2.0 w/ CPE | https://github.com/jakartaee/mail-api |
| Eclipse Angus Mail & Activation | 2.0.5 / 2.0.2 | `org.eclipse.angus:angus-mail`, `angus-activation` | EPL-2.0 / EDL-1.0 | https://github.com/eclipse-ee4j/angus-mail |

## Testing & Verification Libraries

| Library | Version | Coordinates | License | Repository |
| :--- | :--- | :--- | :--- | :--- |
| JUnit 4 | 4.13.2 | `junit:junit` | EPL-1.0 | https://github.com/junit-team/junit4 |
| Robolectric | 4.18.1 | `org.robolectric:robolectric` | MIT | https://github.com/robolectric/robolectric |
| Roborazzi | 1.79.0 | `io.github.takahirom.roborazzi:*` | Apache-2.0 | https://github.com/takahirom/roborazzi |
| OkHttp MockWebServer | 4.12.0 | `com.squareup.okhttp3:mockwebserver` | Apache-2.0 | https://github.com/square/okhttp |
| AndroidX Test & Espresso | 1.7.0 / 1.3.0 / 3.7.0 | `androidx.test:*`, `androidx.test.espresso:espresso-core` | Apache-2.0 | https://github.com/android/android-test |

## Typography & Vector Design Assets

| Asset | Version | Source | License |
| :--- | :--- | :--- | :--- |
| Lucide Icons (51 UI icons) | 1.96.0 | https://lucide.dev/ | ISC |
| Telegram & Discord Brand Marks | 16.41.0 | https://simpleicons.org/ (`simple-icons`) | CC0-1.0 (marks subject to respective brand guidelines) |
| Slack Brand Mark | - | `@thesvg/static` | MIT (mark subject to Slack brand guidelines) |
| Inter Font Family (`regular`, `medium`, `semibold`, `bold`) | - | Google Fonts / rsms/inter | SIL Open Font License 1.1 (OFL-1.1) |
| JetBrains Mono (`regular`, `medium`) | - | JetBrains/JetBrainsMono | SIL Open Font License 1.1 (OFL-1.1) |
