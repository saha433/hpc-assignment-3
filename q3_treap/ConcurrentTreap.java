import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.ReentrantLock;


/* treap node */
class TreapNode {
    int key, priority;
    TreapNode left, right;

    TreapNode(int key) {
        this.key = key;
        this.priority = ThreadLocalRandom.current().nextInt();
    }
}

/* concurrent treap */
class ConcurrentTreapTree {
    private TreapNode root;
    private final ReentrantLock lock = new ReentrantLock();

    private TreapNode rotateRight(TreapNode y) {
        TreapNode x = y.left;
        y.left = x.right;
        x.right = y;
        return x;
    }

    private TreapNode rotateLeft(TreapNode x) {
        TreapNode y = x.right;
        x.right = y.left;
        y.left = x;
        return y;
    }

    private TreapNode insertRec(TreapNode node, int key) {
        if (node == null) return new TreapNode(key);
        if (key < node.key) {
            node.left = insertRec(node.left, key);
            if (node.left.priority > node.priority)
                node = rotateRight(node);
        } else if (key > node.key) {
            node.right = insertRec(node.right, key);
            if (node.right.priority > node.priority)
                node = rotateLeft(node);
        }
        return node;
    }

    public void insert(int key) {
        lock.lock();
        try {
            root = insertRec(root, key);
        } finally {
            lock.unlock();
        }
    }

    public boolean contains(int key) {
        lock.lock();
        try {
            TreapNode c = root;
            while (c != null) {
                if (key < c.key) c = c.left;
                else if (key > c.key) c = c.right;
                else return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }
}

public class ConcurrentTreap {
    public static void main(String[] args) throws Exception {
        int maxKeys = Integer.parseInt(args[0]);
        int duration = Integer.parseInt(args[1]);
        int threads = Integer.parseInt(args[2]);

        ConcurrentTreapTree t = new ConcurrentTreapTree();
        for (int i = 1; i <= maxKeys / 2; i++) t.insert(i);

        AtomicBoolean stop = new AtomicBoolean(false);
        AtomicLong ops = new AtomicLong(0);

        Runnable r = () -> {
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            while (!stop.get()) {
                t.contains(rnd.nextInt(1, maxKeys + 1));
                ops.incrementAndGet();
            }
        };

        Thread[] th = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            th[i] = new Thread(r);
            th[i].start();
        }

        Thread.sleep(duration * 1000L);
        stop.set(true);
        for (Thread x : th) x.join();

        System.out.println("treap throughput: " + (ops.get() / (double) duration));
    }
}
