.class public interface abstract La/Shape;
.super Ljava/lang/Object;
.method public static create()Ljava/lang/String;
    .registers 1
    const-string v0, "static"
    return-object v0
.end method
.method private secret()Ljava/lang/String;
    .registers 2
    const-string v0, "private"
    return-object v0
.end method
.method public name()Ljava/lang/String;
    .registers 2
    invoke-direct {p0}, La/Shape;->secret()Ljava/lang/String;
    move-result-object v0
    return-object v0
.end method

.class public La/Circle;
.super Ljava/lang/Object;
.implements La/Shape;
.implements Ljava/util/Comparator;
.method public constructor <init>()V
    .registers 1
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method
.method public name()Ljava/lang/String;
    .registers 2
    invoke-super {p0}, La/Shape;->name()Ljava/lang/String;
    move-result-object v0
    return-object v0
.end method
.method public compare(Ljava/lang/Object;Ljava/lang/Object;)I
    .registers 4
    const/4 v0, 1
    return v0
.end method
.method public reversed()Ljava/util/Comparator;
    .registers 2
    invoke-super {p0}, Ljava/util/Comparator;->reversed()Ljava/util/Comparator;
    move-result-object v0
    return-object v0
.end method
.method public static shape()Ljava/lang/String;
    .registers 1
    invoke-static {}, La/Shape;->create()Ljava/lang/String;
    move-result-object v0
    return-object v0
.end method
.method public static library()Ljava/util/Comparator;
    .registers 1
    invoke-static {}, Ljava/util/Comparator;->naturalOrder()Ljava/util/Comparator;
    move-result-object v0
    return-object v0
.end method
