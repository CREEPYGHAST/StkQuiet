package android.content;
import java.util.*;
public class Intent {
    public ComponentName component;
    public final Set<String> extras=new HashSet<>();
    public int slot=0;
    public ComponentName getComponent(){return component;}
    public boolean hasExtra(String name){return extras.contains(name);}
    public int getIntExtra(String key,int fallback){return "SLOT_ID".equals(key)?slot:fallback;}
    public ComponentName resolveActivity(android.content.pm.PackageManager pm){return component;}
}
