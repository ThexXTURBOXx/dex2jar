.class public La/Log;
.super Ljava/lang/Object;
.field public static s:Ljava/lang/String;
.method public static add(Ljava/lang/String;)V
    .registers 2
    sget-object v0, La/Log;->s:Ljava/lang/String;
    invoke-virtual {v0, p0}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    sput-object v0, La/Log;->s:Ljava/lang/String;
    return-void
.end method

.class public La/Root;
.super Ljava/lang/Object;
.field public text:Ljava/lang/String;
.method public constructor <init>()V
    .registers 2
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    const-string v0, "Root()"
    invoke-static {v0}, La/Log;->add(Ljava/lang/String;)V
    return-void
.end method
.method public constructor <init>(JLjava/lang/String;D)V
    .registers 8
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    const-string v0, "Root(JLD)"
    invoke-static {v0}, La/Log;->add(Ljava/lang/String;)V
    invoke-static {p1, p2}, Ljava/lang/String;->valueOf(J)Ljava/lang/String;
    move-result-object v0
    invoke-virtual {v0, p3}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    invoke-static {p4, p5}, Ljava/lang/String;->valueOf(D)Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    iput-object v0, p0, La/Root;->text:Ljava/lang/String;
    return-void
.end method
.method constructor <init>(I)V
    .registers 3
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    const-string v0, "Root(I)"
    invoke-static {v0}, La/Log;->add(Ljava/lang/String;)V
    return-void
.end method
.method private constructor <init>(Z)V
    .registers 2
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method
.method public static privateConstructor()La/Root;
    .registers 2
    new-instance v0, La/Root;
    const/4 v1, 0
    invoke-direct {v0, v1}, La/Root;-><init>(Z)V
    return-object v0
.end method

.class public La/Mid;
.super La/Root;
.method public constructor <init>()V
    .registers 2
    invoke-direct {p0}, La/Root;-><init>()V
    const-string v0, "Mid()"
    invoke-static {v0}, La/Log;->add(Ljava/lang/String;)V
    return-void
.end method
.method public constructor <init>(JLjava/lang/String;D)V
    .registers 7
    invoke-direct/range {p0 .. p5}, La/Root;-><init>(JLjava/lang/String;D)V
    const-string v0, "Mid(JLD)"
    invoke-static {v0}, La/Log;->add(Ljava/lang/String;)V
    return-void
.end method

.class public Lb/Leaf;
.super La/Mid;

.class public Lb/Skip;
.super La/Mid;
.method public constructor <init>(JLjava/lang/String;D)V
    .registers 7
    move-object v0, p0
    invoke-direct/range {p0 .. p5}, La/Root;-><init>(JLjava/lang/String;D)V
    const-string v0, "Skip"
    invoke-static {v0}, La/Log;->add(Ljava/lang/String;)V
    return-void
.end method

.class public Lb/Singleton;
.super Ljava/lang/Object;
.field public static final INSTANCE:Lb/Singleton;
.method static constructor <clinit>()V
    .registers 1
    new-instance v0, Lb/Singleton;
    invoke-direct {v0}, Ljava/lang/Object;-><init>()V
    sput-object v0, Lb/Singleton;->INSTANCE:Lb/Singleton;
    return-void
.end method

.class public final Lb/Color;
.super Ljava/lang/Enum;
.field public static final RED:Lb/Color;
.method static constructor <clinit>()V
    .registers 3
    new-instance v0, Lb/Color;
    const-string v1, "RED"
    const/4 v2, 0
    invoke-direct {v0, v1, v2}, Ljava/lang/Enum;-><init>(Ljava/lang/String;I)V
    sput-object v0, Lb/Color;->RED:Lb/Color;
    return-void
.end method

.class public Lb/Failure;
.super Ljava/lang/Exception;

.class public La/Factory;
.super Ljava/lang/Object;
.method public static object()Ljava/lang/Object;
    .registers 1
    new-instance v0, La/Mid;
    invoke-direct {v0}, Ljava/lang/Object;-><init>()V
    return-object v0
.end method
.method public static rootOfMid(JLjava/lang/String;D)La/Root;
    .registers 6
    new-instance v0, La/Mid;
    invoke-direct/range {v0 .. v5}, La/Root;-><init>(JLjava/lang/String;D)V
    return-object v0
.end method
.method public static rootOfLeaf(JLjava/lang/String;D)La/Root;
    .registers 6
    new-instance v0, Lb/Leaf;
    invoke-direct/range {v0 .. v5}, La/Root;-><init>(JLjava/lang/String;D)V
    return-object v0
.end method
.method public static midOfLeaf(JLjava/lang/String;D)La/Root;
    .registers 6
    new-instance v0, Lb/Leaf;
    invoke-direct/range {v0 .. v5}, La/Mid;-><init>(JLjava/lang/String;D)V
    return-object v0
.end method
.method public static inherited()La/Root;
    .registers 1
    new-instance v0, Lb/Leaf;
    invoke-direct {v0}, Lb/Leaf;-><init>()V
    return-object v0
.end method
.method public static packagePrivate(I)La/Root;
    .registers 2
    new-instance v0, Lb/Leaf;
    invoke-direct {v0, p0}, La/Root;-><init>(I)V
    return-object v0
.end method
.method public static failure(Ljava/lang/String;)Ljava/lang/Exception;
    .registers 5
    new-instance v0, Lb/Failure;
    if-nez p0, :given
    new-instance v1, Ljava/lang/String;
    const-string v2, "none"
    invoke-direct {v1, v2}, Ljava/lang/String;-><init>(Ljava/lang/String;)V
    goto :construct
    :given
    move-object v1, p0
    :construct
    move-object v3, v0
    invoke-direct {v3, v1}, Ljava/lang/Exception;-><init>(Ljava/lang/String;)V
    return-object v0
.end method

.class public La/Merge;
.super Ljava/lang/Object;
.method public static merge(Z)Ljava/lang/String;
    .registers 3
    if-eqz p0, :else
    new-instance v1, La/Mid;
    invoke-direct {v1}, La/Mid;-><init>()V
    goto :end
    :else
    new-instance v1, La/Root;
    invoke-direct {v1}, La/Root;-><init>()V
    :end
    iget-object v0, v1, La/Root;->text:Ljava/lang/String;
    return-object v0
.end method

.class public La/MergeReversed;
.super Ljava/lang/Object;
.method public static merge(Z)Ljava/lang/String;
    .registers 3
    if-eqz p0, :else
    new-instance v1, La/Root;
    invoke-direct {v1}, La/Root;-><init>()V
    goto :end
    :else
    new-instance v1, La/Mid;
    invoke-direct {v1}, La/Mid;-><init>()V
    :end
    iget-object v0, v1, La/Root;->text:Ljava/lang/String;
    return-object v0
.end method
