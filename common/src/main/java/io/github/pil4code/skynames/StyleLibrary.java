package io.github.pil4code.skynames;

import java.util.*;

record StyleLibrary(List<String> colors, List<TextGradient> gradients, Map<String,List<String>> groups, Map<String,PersonalStyle> designs, List<String> symbols) {
    static final StyleLibrary EMPTY=new StyleLibrary(null,null,null,null,null);

    // The first linked group wins. Never overwrite the individual profile on disk.
    Map<String,PersonalStyle> resolve(Map<String,PersonalStyle> players) {
        if (designs.isEmpty()) return players;
        var linked=new LinkedHashMap<>(players);
        var assigned=new HashSet<String>();
        groups.forEach((group,members)->{
            var design=designs.get(group);
            if(design!=null) for(String key:members)
                if(players.containsKey(key) && assigned.add(key))
                    linked.put(key,design.forMember(players.get(key)));
        });
        return Collections.unmodifiableMap(linked);
    }

    StyleLibrary {
        colors=colors==null?List.of():colors.stream().filter(c->c!=null && c.matches("[0-9a-fA-F]{6}")).distinct().limit(10).toList();
        gradients=gradients==null?List.of():gradients.stream().filter(g->g!=null && g.isValid()).distinct().limit(5).toList();
        var valid=new LinkedHashMap<String,List<String>>();
        if(groups!=null) groups.forEach((key,value)->{
            if(DesignShare.validName(key) && value!=null)
                valid.put(key,value.stream().filter(Objects::nonNull).distinct().toList());
        });
        groups=Collections.unmodifiableMap(valid);
        var looks=new LinkedHashMap<String,PersonalStyle>();
        if(designs!=null) designs.forEach((k,v)->{if(valid.containsKey(k)&&v!=null) looks.put(k,v);});
        designs=Collections.unmodifiableMap(looks);
        symbols=symbols==null?List.of():symbols.stream().filter(s->s!=null && s.codePointCount(0,s.length())==1).distinct().limit(29).toList();
    }
}
