package org.telegram.messenger;

public final class DGramOriginalTest {
    static void check(boolean test){if(!test)throw new AssertionError();}
    public static void main(String[] args){
        String[] files={"Screenshot.JPG","IMG.HEIC","book.djvu","IMG.heif","IMG.JPEG","scan.PNG","paper.PDF"};
        String[] types={"image/jpeg","image/heif","image/vnd.djvu","application/octet-stream","image/jpg","image/png","application/pdf"};
        boolean[] image=new boolean[files.length];
        for(int i=0;i<image.length;i++){
            image[i]=DGramOriginal.matches(files[i],types[i]);
            check(image[i]==(i!=2 && i!=6));
        }
        check(DGramOriginal.end(image,0)==2 && DGramOriginal.end(image,2)==3 &&
              DGramOriginal.end(image,3)==6 && DGramOriginal.end(image,6)==7);
        boolean[] second={
            DGramOriginal.matches("IMG_1.HEIC","image/heic"),
            DGramOriginal.matches("IMG_2.HEIC","application/octet-stream"),
            DGramOriginal.matches("book.DJVU","application/octet-stream"),
            DGramOriginal.matches("screen.JPG","image/jpeg")
        };
        check(second[0] && second[1] && !second[2] && second[3]);
        check(DGramOriginal.end(second,0)==2 && DGramOriginal.end(second,2)==3 && DGramOriginal.end(second,3)==4);
        check(!DGramOriginal.matches("scan.pdf","image/jpeg"));
        check(!DGramOriginal.matches("scan.jpg","application/pdf"));
        check(!DGramOriginal.matches("x.jpg.djvu","image/jpeg"));
        check(!DGramOriginal.matches("x.jpg.exe","application/octet-stream"));
        check(!DGramOriginal.matches("clip.gif","image/gif"));
        check(!DGramOriginal.matches("sticker.webp","image/webp"));
        check(!DGramOriginal.matches(null,null));
        check(DGramOriginal.matches("A.HEIC",null));
        check(DGramOriginal.matches("a.HEIF","image/heic"));
        check(DGramOriginal.matches("scan.png","IMAGE/PNG; charset=binary"));
        check(DGramOriginal.aspect(100,0)==1 && DGramOriginal.aspect(0,120)==1);
        check(DGramOriginal.aspect(300,400)==.75f && DGramOriginal.aspect(8000,2)==3f);
        System.out.println("DGram original formats, mixed albums, non-photo documents and geometry passed");
    }
}
