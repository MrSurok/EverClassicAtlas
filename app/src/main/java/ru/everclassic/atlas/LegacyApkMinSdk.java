package ru.everclassic.atlas;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;

/** Narrow, fail-closed reader for the numeric uses-sdk attribute in compiled APK manifests. */
final class LegacyApkMinSdk {
    private static final int LIMIT=4*1024*1024;
    static int read(File apk) throws IOException {
        try(ZipFile zip=new ZipFile(apk)) {
            ZipEntry manifest=null;
            java.util.Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()) {ZipEntry e=entries.nextElement();if("AndroidManifest.xml".equals(e.getName())) {if(manifest!=null)throw bad();manifest=e;}}
            if(manifest==null||manifest.getSize()<8||manifest.getSize()>LIMIT)throw bad();
            try(InputStream in=zip.getInputStream(manifest);ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(n>LIMIT-out.size())throw bad();out.write(buf,0,n);}return parse(out.toByteArray());
            }
        }
    }
    static int parse(byte[] bytes)throws IOException {
        if(bytes.length<8||bytes.length>LIMIT)throw bad();
        ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if(u16(b,0)!=3||u16(b,2)!=8||b.getInt(4)!=bytes.length)throw bad();
        int pool=-1,poolEnd=0,map=-1,mapEnd=0,depth=0,min=1;boolean root=false,closed=false,sdk=false;
        java.util.ArrayDeque<Integer> names=new java.util.ArrayDeque<>();
        for(int p=8;p<bytes.length;) {
            if(bytes.length-p<8)throw bad();int type=u16(b,p),header=u16(b,p+2),size=b.getInt(p+4);
            if(header<8||size<header||size>bytes.length-p)throw bad();int end=p+size;
            if(type==1){if(pool!=-1||root||header<28)throw bad();pool=p;poolEnd=end;}
            else if(type==0x180){if(map!=-1||root||pool<0||header!=8||(size-8)%4!=0)throw bad();map=p+8;mapEnd=end;}
            else if(type==0x102){
                if(pool<0||header!=16||size<36||closed)throw bad();int ext=p+header,ns=b.getInt(ext),name=b.getInt(ext+4);
                String tag=str(b,pool,poolEnd,name);
                int start=u16(b,ext+8),stride=u16(b,ext+10),count=u16(b,ext+12);
                if(start<20||stride<20||(long)ext+start+(long)stride*count>end)throw bad();
                if(depth==0){if(root||!"manifest".equals(tag)||ns!=-1)throw bad();root=true;}
                if(depth==1&&"uses-sdk".equals(tag)&&ns==-1){
                    if(sdk)throw bad();sdk=true;boolean found=false;
                    for(int i=0;i<count;i++){
                        int a=ext+start+i*stride,an=b.getInt(a+4),ans=b.getInt(a),raw=b.getInt(a+8);
                        String attr=str(b,pool,poolEnd,an);
                        boolean android=ans>=0&&"http://schemas.android.com/apk/res/android".equals(str(b,pool,poolEnd,ans));
                        int rid=(map>=0&&an>=0&&(long)map+4L*an+4<=mapEnd)?b.getInt(map+4*an):0;
                        if(android&&("minSdkVersion".equals(attr)||rid==0x0101020c)){
                            if(found||rid!=0x0101020c||!"minSdkVersion".equals(attr)||u16(b,a+12)!=8||b.get(a+14)!=0||(b.get(a+15)&255)!=0x10)throw bad();
                            min=b.getInt(a+16);if(min<1)throw bad();found=true;
                            if(raw!=-1&&!Integer.toString(min).equals(str(b,pool,poolEnd,raw)))throw bad();
                        }
                    }
                }
                names.push(name);depth++;
            }else if(type==0x103){if(header!=16||size<24||depth<1||names.pop()!=b.getInt(p+20))throw bad();if(--depth==0)closed=true;}
            else if(type!=0x100&&type!=0x101&&type!=0x104)throw bad();
            p=end;
        }
        if(!root||!closed||depth!=0||!sdk)throw bad();return min;
    }
    private static int u16(ByteBuffer b,int p){return b.getShort(p)&65535;}
    private static String str(ByteBuffer b,int p,int end,int index)throws IOException {
        int count=b.getInt(p+8),styles=b.getInt(p+12),flags=b.getInt(p+16),start=b.getInt(p+20),styleStart=b.getInt(p+24),header=u16(b,p+2);
        if(index<0||index>=count||count<0||styles<0||start<header||(long)p+header+4L*(count+(long)styles)>p+(long)start||p+(long)start>end)throw bad();
        int offset=b.getInt(p+header+4*index);long pos=p+(long)start+offset;int limit=styleStart==0?end:p+styleStart;
        if(offset<0||pos<0||pos>=limit||limit>end||limit<p)throw bad();int q=(int)pos;
        if((flags&256)!=0){int[] a=length8(b,q,limit);int[] z=length8(b,a[1],limit);int n=z[0];q=z[1];if((long)q+n>=limit||b.get(q+n)!=0)throw bad();return new String(b.array(),q,n,StandardCharsets.UTF_8);}
        if(q+2>limit)throw bad();int n=u16(b,q);q+=2;if((n&32768)!=0){if(q+2>limit)throw bad();n=((n&32767)<<16)|u16(b,q);q+=2;}
        if((long)q+2L*n+2>limit||u16(b,q+2*n)!=0)throw bad();return new String(b.array(),q,2*n,StandardCharsets.UTF_16LE);
    }
    private static int[] length8(ByteBuffer b,int q,int end)throws IOException{if(q>=end)throw bad();int n=b.get(q++)&255;if((n&128)!=0){if(q>=end)throw bad();n=((n&127)<<8)|(b.get(q++)&255);}return new int[]{n,q};}
    private static IOException bad(){return new IOException("Invalid or unsupported compiled APK manifest");}
    private LegacyApkMinSdk(){}
}
