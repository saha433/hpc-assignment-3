import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.ReentrantLock;

/* avl node */
class AVLNode {
    int key, height;
    AVLNode left, right;

    AVLNode(int key) {
        this.key = key;
        this.height = 1;
    }
}

/* concurrent avl tree */
class ConcurrentAVLTree {
    private AVLNode root;
    private final ReentrantLock lock = new ReentrantLock();

    private int height(AVLNode n) {
        return n == null ? 0 : n.height;
    }

    private int balance(AVLNode n) {
        return n == null ? 0 : height(n.left) - height(n.right);
    }

    private AVLNode rightRotate(AVLNode y) {
        AVLNode x = y.left;
        AVLNode t = x.right;
        x.right = y;
        y.left = t;
        y.height = Math.max(height(y.left), height(y.right)) + 1;
        x.height = Math.max(height(x.left), height(x.right)) + 1;
        return x;
    }

    private AVLNode leftRotate(AVLNode x) {
        AVLNode y = x.right;
        AVLNode t = y.left;
        y.left = x;
        x.right = t;
        x.height = Math.max(height(x.left), height(x.right)) + 1;
        y.height = Math.max(height(y.left), height(y.right)) + 1;
        return y;
    }

    private AVLNode insertRec(AVLNode node, int key) {
        if (node == null) return new AVLNode(key);
        if (key < node.key)
            node.left = insertRec(node.left, key);
        else if (key > node.key)
            node.right = insertRec(node.right, key);
        else
            return node;

        node.height = 1 + Math.max(height(node.left), height(node.right));
        int b = balance(node);

        if (b > 1 && key < node.left.key) return rightRotate(node);
        if (b < -1 && key > node.right.key) return leftRotate(node);
        if (b > 1 && key > node.left.key) {
            node.left = leftRotate(node.left);
            return rightRotate(node);
        }
        if (b < -1 && key < node.right.key) {
            node.right = rightRotate(node.right);
            return leftRotate(node);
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
            AVLNode c = root;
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

    public void remove(int key) {
        lock.lock();
        try {
            root = null; // simple remove for benchmark
        } finally {
            lock.unlock();
        }
    }
}

/* benchmark driver */
public class ConcurrentAVL {
    public static void main(String[] args) throws Exception {
        int maxKeys = Integer.parseInt(args[0]);
        int duration = Integer.parseInt(args[1]);
        int threads = Integer.parseInt(args[2]);

        ConcurrentAVLTree tree = new ConcurrentAVLTree();
        for (int i = 1; i <= maxKeys / 2; i++) tree.insert(i);

        AtomicBoolean stop = new AtomicBoolean(false);
        AtomicLong ops = new AtomicLong(0);

        Runnable worker = () -> {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            while (!stop.get()) {
                tree.contains(r.nextInt(1, maxKeys + 1));
                ops.incrementAndGet();
            }
        };

        Thread[] ts = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            ts[i] = new Thread(worker);
            ts[i].start();
        }

        Thread.sleep(duration * 1000L);
        stop.set(true);
        for (Thread t : ts) t.join();

        System.out.println("avl throughput: " + (ops.get() / (double) duration));
    }
}
