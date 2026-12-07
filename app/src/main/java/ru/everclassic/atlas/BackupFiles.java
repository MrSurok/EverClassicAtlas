package ru.everclassic.atlas;
import java.io.*;
import java.util.Objects;

final class BackupFiles {
    static void requireSame(String active,String previous,String expectedActive,String expectedPrevious)throws IOException {
        if(active==null||previous==null||active.equals(previous)||!Objects.equals(active,expectedActive)||!Objects.equals(previous,expectedPrevious))throw new IOException("Backup changed; inspect again");
    }
    static long bytes(File directory)throws IOException {
        if(!directory.getAbsoluteFile().equals(directory.getCanonicalFile())||!directory.isDirectory())throw new IOException("Invalid backup directory");
        return walk(directory, "");
    }
    private static long walk(File root,String path)throws IOException {
        File f=path.isEmpty()?root:GenerationFiles.child(root,path);
        if(!f.getAbsoluteFile().equals(f.getCanonicalFile()))throw new IOException("Unexpected symbolic link");
        if(f.isFile())return f.length();
        if(!f.isDirectory())throw new IOException("Unexpected backup entry");
        String[] names=f.list();if(names==null)throw new IOException("Cannot list backup");
        long n=0;for(String name:names){long b=walk(root,path.isEmpty()?name:path+"/"+name);if(b>Long.MAX_VALUE-n)throw new IOException("Backup size overflow");n+=b;}return n;
    }
    private BackupFiles(){}
}
