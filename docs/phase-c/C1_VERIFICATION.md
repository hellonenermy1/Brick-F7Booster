# C1 evidence and limitations

## Phase C · Restriction model and disposable recovery

20 December 2026, 15:12 SGT. The Phase C session model passed 288 checks, including 35 journal interruptions. In a separate capability test on Android API 33, an emulator-only worker applied a temporary restriction to the test APK and exited. A different host process reopened the journal and verified the original AppOps readback. On API 35 an earlier test left an explicit allow entry, so the final test verified the no-op fallback. **The phone APK remains read-only.** Real Shizuku and F7 acceptance remain open under [#2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2).

- [Tested source e5b63a16f4](https://github.com/hellonenermy1/Brick-F7Booster/commit/e5b63a16f4d32298bbf2a713b88ccebe1bc695c2) · [Evidence and limits](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-c/docs/phase-c/C1_VERIFICATION.md) · [Draft PR #4](https://github.com/hellonenermy1/Brick-F7Booster/pull/4)
- [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50594641168) · [Build, emulators and package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50594641161) · [Temporary artifact](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50594641161/artifacts/17353162981)
- Diagnostics APK SHA-256 `c5f51e778778a67424d74e4a0aa37a4591110ee810c0f7af7b4209d8293caebe`. The debug signer differs from B8. Use a clean test environment and preserve any previous app data.

## Verified observations

| API | Instrumentation tests | Apply worker PID | Recovery PID | Time from verified apply to verified restore | Last phase |
| --- | --- | --- | --- | --- | --- |
| 33 | 23 | 3329 | 3328 | 989.9 ms | RESTORED_VERIFIED |
| 35 | 23 | No write | N/A | N/A | DISABLED |

Both emulators returned no operations with framework default allow for the package and UID before the test. On API 35 the test confirmed the same output again and ended without a restriction attempt. On API 33 the package read ignore after apply and again when recovery started. The UID stayed clear. The final package and UID output matched the original. Timing includes host and ADB work. It measures neither performance nor an upper bound on recovery time.

The independently checked archive contains raw reports, build log, signature, manifest, APKs and the exact source from the tested commit. All 49 package inventory hashes were compared with extracted bytes. The post-test evidence and README are separate from the build.

| Artifact | SHA-256 |
| --- | --- |
| GitHub artifact wrapper | `d8f5da28a6bc6f62d8deb981da412f5bcf335c8ab3822524edbdc13b4418d50f` |
| Brick-F7Booster-PhaseC1-Verified-Package.zip | `7f9573a7076de5d535e7cba3799861bb369477e4338978670724fd3448d8760e` |
| PhaseC-Exact-Source.zip | `af4467212a2b3f8cb3e449f8ff7478d6bfd2e9709107bfb1914d98b843d40e4c` |
| Diagnostics APK | `c5f51e778778a67424d74e4a0aa37a4591110ee810c0f7af7b4209d8293caebe` |
| Test APK | `4894e03d4c87682904b3cfad508c77a9ff0dcfe2e431682b51b10920b8a04dc9` |
| Signing certificate | `307da149c303bd31b82f93fe22a469f607efd44ef298e61438b69398319d0852` |

## Audit

The build also passed 2,188 existing JVM assertions, 500 cleanup concurrency rounds, the host parser and recovery controls, Android lint and Phase B tests. See [design, sources, fault matrix and initial failures](PHASE_C.md). The host process test has a controlled writer and an exclusive test target. A manual same-value change is indistinguishable without independent ownership evidence. The test accepts only one exact original representation. It does not establish a general mapping of default modes or qualify a real privileged service.

The model and the host capability experiment are separate. No user-facing write toggle, arbitrary restoration, boot recovery, live game intervention, notification guarantee or FPS claim is enabled. Real-time protections, Shizuku authority and independent storage, full lifecycle and recovery, permission loss, OTA, hardware power loss and physical POCO F7 qualification remain release blockers.

## Supplemental local regression

A separate local JVM run passed 1,200 three-frame sequences. Each had a single invalid observation in one of three positions, with 25 types of invalid input and 16 value variations. None reached the simulated backend. This check is additional to the CI counts. To reproduce it, save the following listing as AdversarialC.java outside the repository, then run from the tested checkout with JDK 17.

```sh
out=$(mktemp -d)
javac --release 17 -Xlint:all -Werror -d "$out" core/src/f7/core/*.java ../AdversarialC.java
java -cp "$out" f7.core.AdversarialC
```

```java
package f7.core;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static f7.core.InitialCleanup.*;
public final class AdversarialC {
    static Identity id(int k){return new Identity("test.app"+k,0,10000+k,1,"a".repeat(64));}
    static final Identity owner=id(1),game=id(2),target=id(3);
    static final CallerGuard.Peer peer=new CallerGuard.Peer(2000,10001,10001,List.of(owner.pkg()),owner);
    static final TransactionAuthority.Backend reject=new TransactionAuthority.Backend(){
        public RecoveryReview.Observation inspect(Identity i){throw new AssertionError("reached backend");}
        public void applyIgnore(Identity i){throw new AssertionError();}
        public void restoreRecorded(Identity i,Recovery.Mode m){throw new AssertionError();}
    };
    public static void main(String[] args)throws IOException {
        var dir=Files.createTempDirectory("f7-extra");
        var store=new Journal.Store(dir);store.initialize();
        int count=0;
        for(int position=0;position<3;position++)for(int bad=0;bad<25;bad++)for(int n=1;n<=16;n++){
            var r=new RestrictionSession(owner,game,List.of(new Protection.Approval(target,false,true)),Set.of(id(4)),RestrictionSession.Profile.SMART_AGGRESSIVE,true,0,2,store,reject);
            for(int k=0;k<3;k++){
                int f=k==position?bad:-1;
                long end=250L*(k+1);
                Identity selected=f==0?id(4):f==1?game:f==2?owner:f==3?new Identity(target.pkg(),0,10003,2,target.cert()):target;
                var frame=new Frame(new Session.Presence(f==4?id(8):game,end,f!=5,f!=6,f!=7,f!=8,f!=9,f==10?Session.Thermal.SEVERE:Session.Thermal.NORMAL),
                     f==11?Window.PICTURE_IN_PICTURE:Window.SINGLE_GAME,f==12?Media.UNKNOWN:Media.CLEAR,
                     f!=13,f!=14,f!=15,new Protection.Evidence(selected,Set.of(),f!=16,end),
                     new ProcessKey(selected,f==17?12+n:1,1),
                     new Metrics.Sample("cpu",end,end-250,end,Metrics.Unit.PERCENT_ONE_CORE,f==18?7.9:8.0+n,f!=19,selected),
                     new Metrics.Sample("load",end,end-250,end,Metrics.Unit.PERCENT_ALL_CORES,f==20?74.99:75.0+n,f!=21,null),
                     f==22?1:1000000000);
                r.observe(f==23?new Session.Token(UUID.randomUUID(),1):r.token(),f==24?null:peer,1,frame,end);
            }
            if(r.attempts()!=0)throw new AssertionError();
            count++;
        }
        if(store.load().blocksSession())throw new AssertionError();
        try(var entries=Files.list(dir)){for(var path:entries.toList())Files.delete(path);}
        Files.delete(dir);
        System.out.println("PASS "+count+" invalid three-frame sequences, no backend reached");
    }
}
```
