package ru.everclassic.atlas;
import android.content.res.AssetManager;
import java.io.*;
import java.util.*;
import java.security.*;

/** Exact bundled Stage19 replacement inventory, generated from the prepared archive. */
final class HdSeedResources {
    static final String PRIOR_HD_MANIFEST_HASH="0f7ac7c5db3d005704689e108148b2b79b70dcf9a498a647424e75625771467e";
    static final long PRIOR_HD_MANIFEST_SIZE=78481L;
    static final int PRIOR_HD_COUNT=385;
    static final String MANIFEST_HASH="488f53b789e1c2b3fd4200ba70f62214a5a3f5d409c29bf76ba2b57c431a0d7d";
    static final long MANIFEST_SIZE=78073L;
    static final int COUNT=383;
    static final String OLD_MANIFEST_HASH="90e014cfd427240df2ff1d3a82c9a76c4e48cb29ef75945556c1a4c3e4ae8bfe";
    static final int OLD_COUNT=398;
    private static final Set<String> REPLACED=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "graphics/04aba972950808ab30d7a9c1454c5131fcfa376eea14d59fc965ae6f98f95be3.png",
        "graphics/0b251fb5f60d4b0e6ac161efd6e64fb7c63753049ce7b2277959d0e6d219335e.png",
        "graphics/1bb198ba4b1224b73a40b78f8a1602e9f680c6bbea13139934d4d70bc03769a4.png",
        "graphics/2913c9e7aca1968ace3f7a68ae60e091ff4f4d6cf4236d844689780d2e9ab5b1.png",
        "graphics/6cf04b736020df8cbc27ceb19c7c7e1ea738d07e593ed5a3ce1de736ab6d909c.png",
        "graphics/85b3015337065f70633d51a5b49365431933ea7f3531d1be883c376329c94ab5.png",
        "graphics/94064d27dccd6b0cad84c63abbad49cfebcb36dd1a11cd581b484bff0fb203af.png",
        "graphics/94e15a1e49dea9659e3800729fb60a8cbaf2ce79d47eefc936e036d04383fd7e.png",
        "graphics/a20e7eb1c2ecc4c13e084bbc865c8f8cf39560f4469f25643df1825c05730c70.png",
        "graphics/ca9aba9f7f3788a0c5834e9b5a6b0b597b7d737cb454d6354224770147af1f2b.png",
        "graphics/cdb7ac89296a4188ac72a3bb8306cf1d3897412bf7556180f0ad6d4d166087a7.png",
        "graphics/df4a336a265ed75a2dc72088255c7d0fa073fdf58351cbc38a2c0bb7b1d6397c.png",
        "graphics/e1fc29826a79c63b7fb75ea7df85cffe19e5d98cf68ab2aec1c31b27e8033c27.png"
    )));
    private static final String[][] META={
        {"antonica","dbbef68addd0d88a4bb344dec757b08ddd38d03e5b2a9279b10150e92d5627bf","f9a969d5d140169eede75a74c378383ecedba25d49ce6fdd71999044e52daa7a"},
        {"commonlands","314a3535aba17bd1a69d0e8018ffe96372555574304cb6823c0297db0476c5c3","abf992c1f3588647a8ffc6e797ac24220284dd2084b0eba4f18bc47d9d26d071"},
        {"enchanted","dcf8eb21869b038afdd4ce0edafeb99a1bdea3830cbdb44d85f71e81865e70bf","edaa35eca7a9244f5e24e3a5e85d0389526ff4c31559cf5376fba02b3c2191ca"},
        {"feerrott","9513e6a1f53da040d883aa862e47c9e71a87d544a0f2b8c2d4d272efab3294d1","9fe1f40c9534d52097c51969d8c30484247f414829872d2b39e3ef1ea4635f09"},
        {"rivervale","34fbd525c430c1a6d6bb42971bc8e801839025dff760c616793907fd20e676e8","4f9d23366a014dff09c79a3d0fb2ff20b4127c0248af34f8ce4e229dc0b51781"},
        {"varsoon","8f0ffc7b69d1ef852010b830086a4b9ef1f94f8db39e36097441801c356c2c92","db6c05b7dcaf543d9153c52728a2143dc468b7498481e0c5cebd62c8777dc764"}
    };
    private static final Set<String> PLACEHOLDERS=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "graphics/1be171b1fd635a18726e728031c5da67146a8c43879f2ae0f5d1ea52163dfe96.png",
        "graphics/92a8ebb1087f3d91c68b4b9473a68e4495205eefe77c383512d30a68a37c5f26.png"
    )));
    static boolean placeholder(String path){return PLACEHOLDERS.contains(path);}
    static boolean replaced(String path){return REPLACED.contains(path)||PLACEHOLDERS.contains(path);}
    static boolean replaced(String generation,String path){return BundledSeedPolicy.ID.equals(generation)?replaced(path):BundledSeedPolicy.PRIOR_HD_ID.equals(generation)&&REPLACED.contains(path);}
    static void verify(AssetManager assets)throws Exception{
        for(String[] m:META){
            String prefix="content/hd_review/"+m[0]+"/";
            verifyFile(assets,prefix+"review.json",m[1],1024*1024);
            verifyFile(assets,prefix+"tiles/manifest.json",m[2],256*1024);
            HdTileSource source=HdTileSource.open(p->assets.open(prefix+"tiles/"+p),false);
            if(!source.manifest.nodeId.equals(m[0]))throw new IOException("HD seed node mismatch");
            for(HdTileManifest.Tile t:source.manifest.tiles.values())verifyFile(assets,prefix+"tiles/"+t.path,t.sha256,2*1024*1024);
        }
    }
    private static void verifyFile(AssetManager assets,String path,String expected,int cap)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");int total=0;
        try(InputStream in=assets.open(path)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(n==0)continue;total+=n;if(total>cap)throw new IOException("HD resource too large");digest.update(b,0,n);}}
        StringBuilder out=new StringBuilder();for(byte v:digest.digest())out.append(String.format(Locale.ROOT,"%02x",v&255));
        if(!expected.equals(out.toString()))throw new IOException("HD seed checksum: "+path);
    }
    private HdSeedResources(){}
}
