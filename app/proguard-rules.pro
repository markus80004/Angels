# ProGuard / R8 rules for EscudoCall
-keep class com.escudocall.app.data.local.** { *; }
-keep class com.escudocall.app.ui.EscudoViewModel {
    public <init>(android.app.Application);
}
-keep class com.escudocall.app.EscudoCallApp { *; }
-keep class com.escudocall.app.service.** { *; }
