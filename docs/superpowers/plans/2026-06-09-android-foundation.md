# Android Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the first runnable Android foundation for Record All: Gradle wrapper, Kotlin/Compose multi-module project, core model/domain tests, design-system tokens, and a records-first mock home screen.

**Architecture:** This phase creates the project shell and the first vertical UI slice without connecting Room yet. Pure Kotlin modules hold model and domain logic; Android UI modules render the confirmed Calm Precision design; the app module owns root navigation and Hilt entry points.

**Tech Stack:** Kotlin 2.4.0, Android Gradle Plugin 9.2.1, Gradle 9.5.1, Jetpack Compose with Compose BOM 2026.05.01, Material 3, Hilt 2.59.2, JUnit/Kotlin test, Android SDK platform 36.

---

## Scope

This plan intentionally implements only the first working foundation. It does not create Room entities, repositories, reminders, calendar, stats charts, notes editing, export, or real sync. Those become separate implementation plans after this foundation builds cleanly.

## File Structure

Create or modify these files:

- Create: `gradlew`
- Create: `gradlew.bat`
- Create: `gradle/wrapper/gradle-wrapper.jar`
- Create: `gradle/wrapper/gradle-wrapper.properties`
- Create: `gradle/libs.versions.toml`
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `local.properties` (ignored by git)
- Create: `app/build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/vetoer/recordall/RecordAllApplication.kt`
- Create: `app/src/main/java/com/vetoer/recordall/MainActivity.kt`
- Create: `app/src/main/java/com/vetoer/recordall/RecordAllRoot.kt`
- Create: `app/src/main/res/drawable/ic_launcher.xml`
- Create: `app/src/main/res/drawable/ic_launcher_round.xml`
- Create: `app/src/main/res/values/styles.xml`
- Create: `core/common/build.gradle.kts`
- Create: `core/common/src/main/kotlin/com/vetoer/recordall/core/common/time/DaysSinceFormatter.kt`
- Create: `core/common/src/test/kotlin/com/vetoer/recordall/core/common/time/DaysSinceFormatterTest.kt`
- Create: `core/model/build.gradle.kts`
- Create: `core/model/src/main/kotlin/com/vetoer/recordall/core/model/RecordModels.kt`
- Create: `core/domain/build.gradle.kts`
- Create: `core/domain/src/main/kotlin/com/vetoer/recordall/core/domain/stats/IntervalStatsCalculator.kt`
- Create: `core/domain/src/test/kotlin/com/vetoer/recordall/core/domain/stats/IntervalStatsCalculatorTest.kt`
- Create: `core/ui/build.gradle.kts`
- Create: `core/ui/src/main/kotlin/com/vetoer/recordall/core/ui/theme/RecordAllColors.kt`
- Create: `core/ui/src/main/kotlin/com/vetoer/recordall/core/ui/theme/RecordAllTheme.kt`
- Create: `core/ui/src/main/kotlin/com/vetoer/recordall/core/ui/component/ItemOverviewRow.kt`
- Create: `feature/records/build.gradle.kts`
- Create: `feature/records/src/main/kotlin/com/vetoer/recordall/feature/records/RecordsScreen.kt`
- Create: `feature/records/src/main/kotlin/com/vetoer/recordall/feature/records/RecordPreviewData.kt`
- Modify: `.gitignore`

## Task 1: Bootstrap Gradle Wrapper And SDK Config

**Files:**
- Create: `gradlew`
- Create: `gradlew.bat`
- Create: `gradle/wrapper/gradle-wrapper.jar`
- Create: `gradle/wrapper/gradle-wrapper.properties`
- Create: `local.properties`
- Modify: `.gitignore`

- [ ] **Step 1: Create Gradle wrapper files**

Run:

```bash
mkdir -p gradle/wrapper
tmp_dir="$(mktemp -d)"
curl -fsSL -o "$tmp_dir/gradle.zip" https://services.gradle.org/distributions/gradle-9.5.1-bin.zip
unzip -q "$tmp_dir/gradle.zip" "gradle-9.5.1/lib/plugins/gradle-wrapper-9.5.1.jar" -d "$tmp_dir"
cp "$tmp_dir/gradle-9.5.1/lib/plugins/gradle-wrapper-9.5.1.jar" gradle/wrapper/gradle-wrapper.jar
rm -rf "$tmp_dir"
```

Expected: `gradle/wrapper/gradle-wrapper.jar` exists.

- [ ] **Step 2: Create `gradle/wrapper/gradle-wrapper.properties`**

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-9.5.1-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

- [ ] **Step 3: Create executable `gradlew`**

```sh
#!/bin/sh

APP_HOME=$(cd "$(dirname "$0")" && pwd -P) || exit
CLASSPATH=$APP_HOME/gradle/wrapper/gradle-wrapper.jar

DEFAULT_JVM_OPTS='"-Xmx64m" "-Xms64m"'

if [ -n "$JAVA_HOME" ]; then
  JAVACMD="$JAVA_HOME/bin/java"
else
  JAVACMD=java
fi

exec "$JAVACMD" $DEFAULT_JVM_OPTS $JAVA_OPTS $GRADLE_OPTS \
  -Dorg.gradle.appname=gradlew \
  -classpath "$CLASSPATH" \
  org.gradle.wrapper.GradleWrapperMain "$@"
```

Run:

```bash
chmod +x gradlew
```

Expected: `./gradlew --version` can start downloading Gradle.

- [ ] **Step 4: Create `gradlew.bat`**

```bat
@rem Gradle startup script for Windows
@echo off
set APP_HOME=%~dp0
set CLASSPATH=%APP_HOME%\gradle\wrapper\gradle-wrapper.jar

if defined JAVA_HOME (
  set JAVA_EXE=%JAVA_HOME%\bin\java.exe
) else (
  set JAVA_EXE=java.exe
)

"%JAVA_EXE%" -Dorg.gradle.appname=gradlew -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
```

- [ ] **Step 5: Create local SDK config**

```properties
sdk.dir=/Users/admin/Library/Android/sdk
```

Save it as `local.properties`.

- [ ] **Step 6: Ensure local files are ignored**

`.gitignore` must contain:

```gitignore
.gradle/
.idea/
.superpowers/
build/
local.properties
*.iml
```

- [ ] **Step 7: Verify wrapper starts**

Run:

```bash
./gradlew --version
```

Expected: command exits 0 and prints `Gradle 9.5.1`.

- [ ] **Step 8: Commit**

```bash
git add .gitignore gradlew gradlew.bat gradle/wrapper
git commit -m "chore: add Gradle wrapper"
```

## Task 2: Configure Root Build And Module Graph

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle/libs.versions.toml`

- [ ] **Step 1: Create `settings.gradle.kts`**

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "RecordAll"

include(":app")
include(":core:common")
include(":core:model")
include(":core:domain")
include(":core:ui")
include(":feature:records")
```

- [ ] **Step 2: Create root `build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.kapt) apply false
    alias(libs.plugins.hilt) apply false
}
```

- [ ] **Step 3: Create `gradle/libs.versions.toml`**

```toml
[versions]
agp = "9.2.1"
kotlin = "2.4.0"
composeBom = "2026.05.01"
activityCompose = "1.13.0"
androidxCore = "1.19.0"
lifecycle = "2.10.0"
navigation = "2.9.8"
hilt = "2.59.2"
junit = "4.13.2"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "androidxCore" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
androidx-lifecycle-runtime-ktx = { group = "androidx.lifecycle", name = "lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigation" }
compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
compose-ui = { group = "androidx.compose.ui", name = "ui" }
compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
compose-material3 = { group = "androidx.compose.material3", name = "material3" }
hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-compiler = { group = "com.google.dagger", name = "hilt-compiler", version.ref = "hilt" }
junit = { group = "junit", name = "junit", version.ref = "junit" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-jvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-kapt = { id = "org.jetbrains.kotlin.kapt", version.ref = "kotlin" }
hilt = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
```

- [ ] **Step 4: Verify module graph**

Run:

```bash
./gradlew projects
```

Expected: fails because included modules do not have build files yet. The failure should mention missing project directories or build files, not dependency resolution.

- [ ] **Step 5: Commit**

```bash
git add settings.gradle.kts build.gradle.kts gradle/libs.versions.toml
git commit -m "chore: configure Gradle modules"
```

## Task 3: Add Core Model Module

**Files:**
- Create: `core/model/build.gradle.kts`
- Create: `core/model/src/main/kotlin/com/vetoer/recordall/core/model/RecordModels.kt`

- [ ] **Step 1: Create `core/model/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}
```

- [ ] **Step 2: Create domain models**

```kotlin
package com.vetoer.recordall.core.model

import java.time.Instant

@JvmInline
value class EntityId(val value: String)

enum class SyncState {
    LOCAL_ONLY,
    PENDING_CREATE,
    PENDING_UPDATE,
    PENDING_DELETE,
    SYNCED,
    CONFLICT
}

data class TrackableItem(
    val id: EntityId,
    val name: String,
    val description: String? = null,
    val iconKey: String? = null,
    val colorKey: String? = null,
    val sortOrder: Int = 0,
    val archivedAt: Instant? = null,
    val reminderEnabled: Boolean = false,
    val reminderThresholdDays: Int? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    val version: Long = 1,
    val syncState: SyncState = SyncState.LOCAL_ONLY
)

data class EventRecord(
    val id: EntityId,
    val itemId: EntityId,
    val occurredAt: Instant,
    val timeZoneId: String,
    val note: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    val version: Long = 1,
    val syncState: SyncState = SyncState.LOCAL_ONLY
)

data class Note(
    val id: EntityId,
    val title: String,
    val body: String,
    val linkedItemId: EntityId? = null,
    val linkedEventId: EntityId? = null,
    val pinned: Boolean = false,
    val archivedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
    val version: Long = 1,
    val syncState: SyncState = SyncState.LOCAL_ONLY
)

data class ItemOverview(
    val item: TrackableItem,
    val lastOccurredAt: Instant?,
    val daysSinceLast: Long?,
    val latestNote: String?,
    val attentionRequired: Boolean
)
```

- [ ] **Step 3: Verify compile**

Run:

```bash
./gradlew :core:model:compileKotlin
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add core/model
git commit -m "feat: add core record models"
```

## Task 4: Add Common Date Utility With TDD

**Files:**
- Create: `core/common/build.gradle.kts`
- Create: `core/common/src/test/kotlin/com/vetoer/recordall/core/common/time/DaysSinceFormatterTest.kt`
- Create: `core/common/src/main/kotlin/com/vetoer/recordall/core/common/time/DaysSinceFormatter.kt`

- [ ] **Step 1: Create `core/common/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(kotlin("test"))
}
```

- [ ] **Step 2: Write failing test**

```kotlin
package com.vetoer.recordall.core.common.time

import kotlin.test.Test
import kotlin.test.assertEquals
import java.time.LocalDate

class DaysSinceFormatterTest {
    @Test
    fun returnsZeroForToday() {
        val result = DaysSinceFormatter.daysBetween(
            lastDate = LocalDate.parse("2026-06-09"),
            today = LocalDate.parse("2026-06-09")
        )

        assertEquals(0, result)
    }

    @Test
    fun returnsPositiveDayDistance() {
        val result = DaysSinceFormatter.daysBetween(
            lastDate = LocalDate.parse("2026-05-04"),
            today = LocalDate.parse("2026-06-09")
        )

        assertEquals(36, result)
    }
}
```

- [ ] **Step 3: Run test to verify failure**

Run:

```bash
./gradlew :core:common:test --tests "com.vetoer.recordall.core.common.time.DaysSinceFormatterTest"
```

Expected: FAIL with unresolved reference `DaysSinceFormatter`.

- [ ] **Step 4: Implement utility**

```kotlin
package com.vetoer.recordall.core.common.time

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object DaysSinceFormatter {
    fun daysBetween(lastDate: LocalDate, today: LocalDate): Long {
        return ChronoUnit.DAYS.between(lastDate, today).coerceAtLeast(0)
    }
}
```

- [ ] **Step 5: Run test to verify pass**

Run:

```bash
./gradlew :core:common:test --tests "com.vetoer.recordall.core.common.time.DaysSinceFormatterTest"
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add core/common
git commit -m "feat: add days-since date utility"
```

## Task 5: Add Domain Statistics Calculator With TDD

**Files:**
- Create: `core/domain/build.gradle.kts`
- Create: `core/domain/src/test/kotlin/com/vetoer/recordall/core/domain/stats/IntervalStatsCalculatorTest.kt`
- Create: `core/domain/src/main/kotlin/com/vetoer/recordall/core/domain/stats/IntervalStatsCalculator.kt`

- [ ] **Step 1: Create `core/domain/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core:model"))
    testImplementation(kotlin("test"))
}
```

- [ ] **Step 2: Write failing tests**

```kotlin
package com.vetoer.recordall.core.domain.stats

import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.EventRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import java.time.Instant

class IntervalStatsCalculatorTest {
    private val itemId = EntityId("tennis")

    @Test
    fun returnsEmptyStatsForNoEvents() {
        val stats = IntervalStatsCalculator.calculate(emptyList())

        assertEquals(0, stats.totalCount)
        assertNull(stats.latestOccurredAt)
        assertNull(stats.averageIntervalDays)
        assertNull(stats.longestIntervalDays)
    }

    @Test
    fun calculatesLatestAverageAndLongestIntervals() {
        val events = listOf(
            event("1", "2026-06-01T10:00:00Z"),
            event("2", "2026-06-05T10:00:00Z"),
            event("3", "2026-06-14T10:00:00Z")
        )

        val stats = IntervalStatsCalculator.calculate(events)

        assertEquals(3, stats.totalCount)
        assertEquals(Instant.parse("2026-06-14T10:00:00Z"), stats.latestOccurredAt)
        assertEquals(6.5, stats.averageIntervalDays)
        assertEquals(9, stats.longestIntervalDays)
    }

    private fun event(id: String, occurredAt: String): EventRecord {
        val instant = Instant.parse(occurredAt)
        return EventRecord(
            id = EntityId(id),
            itemId = itemId,
            occurredAt = instant,
            timeZoneId = "America/Los_Angeles",
            createdAt = instant,
            updatedAt = instant
        )
    }
}
```

- [ ] **Step 3: Run test to verify failure**

Run:

```bash
./gradlew :core:domain:test --tests "com.vetoer.recordall.core.domain.stats.IntervalStatsCalculatorTest"
```

Expected: FAIL with unresolved reference `IntervalStatsCalculator`.

- [ ] **Step 4: Implement calculator**

```kotlin
package com.vetoer.recordall.core.domain.stats

import com.vetoer.recordall.core.model.EventRecord
import java.time.Duration
import java.time.Instant

data class IntervalStats(
    val totalCount: Int,
    val latestOccurredAt: Instant?,
    val averageIntervalDays: Double?,
    val longestIntervalDays: Long?
)

object IntervalStatsCalculator {
    fun calculate(events: List<EventRecord>): IntervalStats {
        val activeEvents = events
            .filter { it.deletedAt == null }
            .sortedBy { it.occurredAt }

        if (activeEvents.isEmpty()) {
            return IntervalStats(
                totalCount = 0,
                latestOccurredAt = null,
                averageIntervalDays = null,
                longestIntervalDays = null
            )
        }

        val intervals = activeEvents
            .zipWithNext()
            .map { (previous, next) ->
                Duration.between(previous.occurredAt, next.occurredAt).toDays()
            }

        return IntervalStats(
            totalCount = activeEvents.size,
            latestOccurredAt = activeEvents.last().occurredAt,
            averageIntervalDays = intervals.takeIf { it.isNotEmpty() }?.average(),
            longestIntervalDays = intervals.maxOrNull()
        )
    }
}
```

- [ ] **Step 5: Run test to verify pass**

Run:

```bash
./gradlew :core:domain:test --tests "com.vetoer.recordall.core.domain.stats.IntervalStatsCalculatorTest"
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add core/domain
git commit -m "feat: add interval stats calculator"
```

## Task 6: Add Compose Design System Module

**Files:**
- Create: `core/ui/build.gradle.kts`
- Create: `core/ui/src/main/kotlin/com/vetoer/recordall/core/ui/theme/RecordAllColors.kt`
- Create: `core/ui/src/main/kotlin/com/vetoer/recordall/core/ui/theme/RecordAllTheme.kt`
- Create: `core/ui/src/main/kotlin/com/vetoer/recordall/core/ui/component/ItemOverviewRow.kt`

- [ ] **Step 1: Create `core/ui/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.vetoer.recordall.core.ui"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
}

kapt {
    correctErrorTypes = true
}
```

- [ ] **Step 2: Create `RecordAllColors.kt`**

```kotlin
package com.vetoer.recordall.core.ui.theme

import androidx.compose.ui.graphics.Color

object RecordAllColors {
    val SurfaceCanvas = Color(0xFFF7F8F6)
    val SurfaceBase = Color(0xFFFFFFFF)
    val SurfaceSubtle = Color(0xFFEEF3F0)
    val InkPrimary = Color(0xFF20242A)
    val InkSecondary = Color(0xFF66707A)
    val InkTertiary = Color(0xFF9AA3AD)
    val LineSubtle = Color(0xFFDDE4E0)
    val AccentPrimary = Color(0xFF2F6F5E)
    val AccentBlue = Color(0xFF3E6FD8)
    val AccentCoral = Color(0xFFD86F5B)
    val AccentAmber = Color(0xFFC9912E)
    val AccentViolet = Color(0xFF7B61C8)
}
```

- [ ] **Step 3: Create `RecordAllTheme.kt`**

```kotlin
package com.vetoer.recordall.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = RecordAllColors.AccentPrimary,
    secondary = RecordAllColors.AccentBlue,
    tertiary = RecordAllColors.AccentViolet,
    background = RecordAllColors.SurfaceCanvas,
    surface = RecordAllColors.SurfaceBase,
    onPrimary = RecordAllColors.SurfaceBase,
    onSecondary = RecordAllColors.SurfaceBase,
    onTertiary = RecordAllColors.SurfaceBase,
    onBackground = RecordAllColors.InkPrimary,
    onSurface = RecordAllColors.InkPrimary,
    outline = RecordAllColors.LineSubtle
)

@Composable
fun RecordAllTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = MaterialTheme.typography,
        content = content
    )
}
```

- [ ] **Step 4: Create `ItemOverviewRow.kt`**

```kotlin
package com.vetoer.recordall.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vetoer.recordall.core.ui.theme.RecordAllColors
import com.vetoer.recordall.core.ui.theme.RecordAllTheme

@Composable
fun ItemOverviewRow(
    name: String,
    lastSummary: String,
    daysSinceLast: Long?,
    attentionRequired: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = RecordAllColors.SurfaceBase,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 8.dp, height = 36.dp)
                    .background(accentColor, RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = RecordAllColors.InkPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = lastSummary,
                    color = if (attentionRequired) RecordAllColors.AccentCoral else RecordAllColors.InkSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = daysSinceLast?.toString() ?: "-",
                    color = RecordAllColors.InkPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 28.sp
                )
                Text(
                    text = if (daysSinceLast == null) "未记录" else "天前",
                    color = RecordAllColors.InkSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Preview
@Composable
private fun ItemOverviewRowPreview() {
    RecordAllTheme {
        ItemOverviewRow(
            name = "打网球",
            lastSummary = "上次 6月3日 · 有笔记",
            daysSinceLast = 5,
            attentionRequired = false,
            accentColor = RecordAllColors.AccentPrimary,
            onClick = {}
        )
    }
}
```

- [ ] **Step 5: Verify compile**

Run:

```bash
./gradlew :core:ui:compileDebugKotlin
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add core/ui
git commit -m "feat: add Compose design system foundation"
```

## Task 7: Add Records Feature Screen With Mock Data

**Files:**
- Create: `feature/records/build.gradle.kts`
- Create: `feature/records/src/main/kotlin/com/vetoer/recordall/feature/records/RecordPreviewData.kt`
- Create: `feature/records/src/main/kotlin/com/vetoer/recordall/feature/records/RecordsScreen.kt`

- [ ] **Step 1: Create `feature/records/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.vetoer.recordall.feature.records"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }
}

dependencies {
    implementation(project(":core:ui"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
}
```

- [ ] **Step 2: Create `RecordPreviewData.kt`**

```kotlin
package com.vetoer.recordall.feature.records

import androidx.compose.ui.graphics.Color
import com.vetoer.recordall.core.ui.theme.RecordAllColors

data class RecordItemPreview(
    val name: String,
    val lastSummary: String,
    val daysSinceLast: Long?,
    val attentionRequired: Boolean,
    val accentColor: Color
)

object RecordPreviewData {
    val items = listOf(
        RecordItemPreview(
            name = "理发",
            lastSummary = "上次 5月3日 · 30天提醒",
            daysSinceLast = 36,
            attentionRequired = true,
            accentColor = RecordAllColors.AccentCoral
        ),
        RecordItemPreview(
            name = "打网球",
            lastSummary = "上次 6月3日 · 有笔记",
            daysSinceLast = 5,
            attentionRequired = false,
            accentColor = RecordAllColors.AccentPrimary
        ),
        RecordItemPreview(
            name = "体检",
            lastSummary = "上次 3月18日",
            daysSinceLast = 82,
            attentionRequired = false,
            accentColor = RecordAllColors.AccentBlue
        ),
        RecordItemPreview(
            name = "换牙刷",
            lastSummary = "上次 5月24日",
            daysSinceLast = 15,
            attentionRequired = false,
            accentColor = RecordAllColors.AccentAmber
        )
    )
}
```

- [ ] **Step 3: Create `RecordsScreen.kt`**

```kotlin
package com.vetoer.recordall.feature.records

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vetoer.recordall.core.ui.component.ItemOverviewRow
import com.vetoer.recordall.core.ui.theme.RecordAllColors
import com.vetoer.recordall.core.ui.theme.RecordAllTheme

@Composable
fun RecordsRoute(modifier: Modifier = Modifier) {
    RecordsScreen(
        items = RecordPreviewData.items,
        modifier = modifier
    )
}

@Composable
fun RecordsScreen(
    items: List<RecordItemPreview>,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {},
                containerColor = RecordAllColors.AccentPrimary,
                contentColor = RecordAllColors.SurfaceBase
            ) {
                Text(text = "+", style = MaterialTheme.typography.headlineSmall)
            }
        },
        containerColor = RecordAllColors.SurfaceCanvas
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(RecordAllColors.SurfaceCanvas)
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "6月9日 周二",
                        color = RecordAllColors.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "记录",
                        color = RecordAllColors.InkPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SummaryTile(
                            label = "本月记录",
                            value = "12",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryTile(
                            label = "需要关注",
                            value = "3",
                            accent = RecordAllColors.AccentCoral,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                        Text(text = "快速记录一次")
                    }
                }
            }

            items(items) { item ->
                ItemOverviewRow(
                    name = item.name,
                    lastSummary = item.lastSummary,
                    daysSinceLast = item.daysSinceLast,
                    attentionRequired = item.attentionRequired,
                    accentColor = item.accentColor,
                    onClick = {}
                )
            }
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color = RecordAllColors.InkPrimary
) {
    Surface(
        modifier = modifier,
        color = RecordAllColors.SurfaceBase,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                color = accent,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                color = RecordAllColors.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Preview
@Composable
private fun RecordsScreenPreview() {
    RecordAllTheme {
        RecordsScreen(items = RecordPreviewData.items)
    }
}
```

- [ ] **Step 4: Verify compile**

Run:

```bash
./gradlew :feature:records:compileDebugKotlin
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
git add feature/records
git commit -m "feat: add records home UI slice"
```

## Task 8: Add App Module And Root Navigation Shell

**Files:**
- Create: `app/build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/vetoer/recordall/RecordAllApplication.kt`
- Create: `app/src/main/java/com/vetoer/recordall/MainActivity.kt`
- Create: `app/src/main/java/com/vetoer/recordall/RecordAllRoot.kt`

- [ ] **Step 1: Create `app/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.vetoer.recordall"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.vetoer.recordall"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }
}

dependencies {
    implementation(project(":core:ui"))
    implementation(project(":feature:records"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.hilt.android)
    kapt(libs.hilt.compiler)
    debugImplementation(libs.compose.ui.tooling)
}
```

- [ ] **Step 2: Create `AndroidManifest.xml`**

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:name=".RecordAllApplication"
        android:allowBackup="true"
        android:icon="@drawable/ic_launcher"
        android:label="Record All"
        android:roundIcon="@drawable/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.RecordAll">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

- [ ] **Step 3: Add minimal resources required by the manifest**

Create `app/src/main/res/values/styles.xml`:

```xml
<resources>
    <style name="Theme.RecordAll" parent="android:style/Theme.Material.Light.NoActionBar" />
</resources>
```

Create `app/src/main/res/drawable/ic_launcher.xml`:

```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="48dp"
    android:height="48dp"
    android:viewportWidth="48"
    android:viewportHeight="48">
    <path android:fillColor="#2F6F5E" android:pathData="M8,8h32v32h-32z" />
    <path android:fillColor="#FFFFFF" android:pathData="M16,17h16v4h-16zM16,25h12v4h-12z" />
</vector>
```

Create `app/src/main/res/drawable/ic_launcher_round.xml` with the same content as `ic_launcher.xml`.

- [ ] **Step 4: Create `RecordAllApplication.kt`**

```kotlin
package com.vetoer.recordall

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class RecordAllApplication : Application()
```

- [ ] **Step 5: Create `MainActivity.kt`**

```kotlin
package com.vetoer.recordall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.vetoer.recordall.core.ui.theme.RecordAllTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RecordAllTheme {
                RecordAllRoot()
            }
        }
    }
}
```

- [ ] **Step 6: Create `RecordAllRoot.kt`**

```kotlin
package com.vetoer.recordall

import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.vetoer.recordall.core.ui.theme.RecordAllColors
import com.vetoer.recordall.feature.records.RecordsRoute

@Composable
fun RecordAllRoot() {
    Scaffold(
        containerColor = RecordAllColors.SurfaceCanvas,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                listOf("记录", "日历", "统计", "笔记", "设置").forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = index == 0,
                        onClick = {},
                        icon = { Text(text = label.take(1)) },
                        label = { Text(text = label) }
                    )
                }
            }
        }
    ) { padding ->
        RecordsRoute(modifier = Modifier.padding(padding))
    }
}
```

- [ ] **Step 7: Verify app compile**

Run:

```bash
./gradlew :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 8: Commit**

```bash
git add app
git commit -m "feat: add runnable Android app shell"
```

## Task 9: Final Foundation Verification

**Files:**
- Modify: `docs/implementation-roadmap.md`

- [ ] **Step 1: Mark foundation progress in roadmap**

Add this section near the top of `docs/implementation-roadmap.md`:

```markdown
## 当前实施状态

- Android 多模块项目骨架已创建。
- 记录首页已有 Compose 静态 UI 切片。
- 设计 token 已落入 `core:ui`。
- 核心日期和统计逻辑已有第一批 JVM 单元测试。
```

- [ ] **Step 2: Run unit tests**

Run:

```bash
./gradlew :core:common:test :core:domain:test
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Run app build**

Run:

```bash
./gradlew :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Confirm git state**

Run:

```bash
git status --short --branch
```

Expected: only `docs/implementation-roadmap.md` is modified.

- [ ] **Step 5: Commit**

```bash
git add docs/implementation-roadmap.md
git commit -m "docs: note Android foundation progress"
```

## Implementation Notes

- If `./gradlew --version` fails because the wrapper JAR is invalid, use the Gradle distribution extraction command in Task 1 again and replace `gradle/wrapper/gradle-wrapper.jar`.
- If AGP 9.2.1 rejects Gradle 9.5.1, switch only the Gradle distribution to the minimum compatible 9.x version printed by the error, then rerun `./gradlew --version` and `./gradlew :app:assembleDebug`.
- Keep `local.properties` uncommitted because it contains a machine-specific SDK path.

## Self-Review

- Spec coverage: this plan covers project bootstrap, module boundaries, Kotlin/Compose setup, design token foundation, records-first home UI slice, and first domain tests. Data persistence, reminders, calendar, stats charts, notes, export, and sync are intentionally deferred to later plans.
- Placeholder scan: each step has concrete files, commands, expected results, and code where needed.
- Type consistency: package names, Gradle module names, model names, and function names match across tasks.
