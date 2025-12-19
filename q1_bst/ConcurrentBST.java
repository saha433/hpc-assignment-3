import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

/* bst node */
class Node {
    int key;
    Node left, right;

    Node(int key) {
        this.key = key;
    }
}

/* concurrent bst using coarse grained locking */
class ConcurrentBSTree {
    private Node root;
    private final ReentrantLock treeLock = new ReentrantLock();

    public boolean insert(int key) {
        treeLock.lock();
        try {
            root = insertRec(root, key);
            return true;
        } finally {
            treeLock.unlock();
        }
    }

    private Node insertRec(Node node, int key) {
        if (node == null)
            return new Node(key);
        if (key < node.key)
            node.left = insertRec(node.left, key);
        else if (key > node.key)
            node.right = insertRec(node.right, key);
        return node;
    }

    public boolean contains(int key) {
        treeLock.lock();
        try {
            Node curr = root;
            while (curr != null) {
                if (key < curr.key)
                    curr = curr.left;
                else if (key > curr.key)
                    curr = curr.right;
                else
                    return true;
            }
            return false;
        } finally {
            treeLock.unlock();
        }
    }

    public boolean remove(int key) {
        treeLock.lock();
        try {
            root = removeRec(root, key);
            return true;
        } finally {
            treeLock.unlock();
        }
    }

    private Node removeRec(Node node, int key) {
        if (node == null) return null;

        if (key < node.key) {
            node.left = removeRec(node.left, key);
        } else if (key > node.key) {
            node.right = removeRec(node.right, key);
        } else {
            if (node.left == null) return node.right;
            if (node.right == null) return node.left;

            Node successor = minValueNode(node.right);
            node.key = successor.key;
            node.right = removeRec(node.right, successor.key);
        }
        return node;
    }

    private Node minValueNode(Node node) {
        while (node.left != null)
            node = node.left;
        return node;
    }
}

/* worker thread performing operations */
class Worker implements Runnable {
    private final ConcurrentBSTree bst;
    private final int maxKey;
    private final int cPerc, iPerc, dPerc;
    private final AtomicBoolean stop;
    private final AtomicLong ops;

    Worker(ConcurrentBSTree bst, int maxKey, int c, int i, int d,
           AtomicBoolean stop, AtomicLong ops) {
        this.bst = bst;
        this.maxKey = maxKey;
        this.cPerc = c;
        this.iPerc = i;
        this.dPerc = d;
        this.stop = stop;
        this.ops = ops;
    }

    @Override
    public void run() {
        ThreadLocalRandom rand = ThreadLocalRandom.current();

        while (!stop.get()) {
            int key = rand.nextInt(1, maxKey + 1);
            int op = rand.nextInt(100);

            if (op < cPerc) {
                bst.contains(key);
            } else if (op < cPerc + iPerc) {
                bst.insert(key);
            } else {
                bst.remove(key);
            }
            ops.incrementAndGet();
        }
    }
}

/* main benchmark driver */
public class ConcurrentBST {

    private static int[] parseWorkload(String w) {
        String[] parts = w.split("-");
        int c = Integer.parseInt(parts[0].replace("C", ""));
        int i = Integer.parseInt(parts[1].replace("I", ""));
        int d = Integer.parseInt(parts[2].replace("D", ""));
        return new int[]{c, i, d};
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 4) {
            System.out.println("usage:");
            System.out.println("java ConcurrentBST <maxKeys> <durationSec> <threads> <workload>");
            System.exit(1);
        }

        int maxKeys = Integer.parseInt(args[0]);
        int duration = Integer.parseInt(args[1]);
        int threads = Integer.parseInt(args[2]);
        String workload = args[3];

        int[] wl = parseWorkload(workload);

        ConcurrentBSTree bst = new ConcurrentBSTree();

        /* prefill 50 percent of the keys */
        for (int i = 1; i <= maxKeys / 2; i++) {
            bst.insert(i);
        }

        AtomicBoolean stop = new AtomicBoolean(false);
        AtomicLong totalOps = new AtomicLong(0);

        Thread[] workers = new Thread[threads];

        long start = System.nanoTime();

        for (int i = 0; i < threads; i++) {
            workers[i] = new Thread(
                    new Worker(bst, maxKeys, wl[0], wl[1], wl[2], stop, totalOps)
            );
            workers[i].start();
        }

        Thread.sleep(duration * 1000L);
        stop.set(true);

        for (Thread t : workers) t.join();

        long end = System.nanoTime();

        double elapsedSec = (end - start) / 1e9;
        long ops = totalOps.get();
        double throughput = ops / elapsedSec;

        System.out.println("concurrent binary search tree (java)");
        System.out.println("threads      : " + threads);
        System.out.println("workload     : " + workload);
        System.out.println("total ops    : " + ops);
        System.out.println("duration(s)  : " + elapsedSec);
        System.out.println("throughput   : " + throughput + " ops/sec");
    }
}
