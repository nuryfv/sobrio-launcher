package app.sobrio.launcher;

import android.content.ComponentName;
import android.content.pm.LauncherActivityInfo;
import android.os.UserHandle;

final class AppItem {
    final LauncherActivityInfo info;
    final ComponentName component;
    final UserHandle user;
    /** Identificador estable: componente + perfil (personal o de trabajo). */
    final String key;
    final String label;
    /** Nombre visible: el original o el que puso el usuario. */
    String name;
    String normalized;

    AppItem(LauncherActivityInfo info, long userSerial) {
        this.info = info;
        component = info.getComponentName();
        user = info.getUser();
        key = component.flattenToShortString() + "#" + userSerial;
        CharSequence text = info.getLabel();
        label = text == null || text.length() == 0 ? component.getPackageName() : text.toString();
        setName(label);
    }

    void setName(String value) {
        name = value;
        normalized = Logic.normalize(value);
    }
}
