package com.phytoncider.browse2app;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** 사이트 순서를 끌어서 바꾸는 화면. 바꾸는 즉시 저장한다. */
public class ReorderActivity extends AppCompatActivity {

    private Config config;
    private List<Config.Profile> list;
    private Config.Profile activeRef;
    private RecyclerView recycler;
    private ItemTouchHelper helper;
    private Adapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reorder);
        EdgeInsets.apply(this);
        setTitle(R.string.reorder_title);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        config = new Config(this);
        list = config.profiles();
        if (list.isEmpty()) {
            Toast.makeText(this, R.string.reorder_empty, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        activeRef = list.get(config.activeIndex());

        recycler = findViewById(R.id.reorder_list);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new Adapter();
        recycler.setAdapter(adapter);

        helper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder from,
                                  @NonNull RecyclerView.ViewHolder to) {
                int a = from.getBindingAdapterPosition();
                int b = to.getBindingAdapterPosition();
                if (a < 0 || b < 0) return false;
                Config.Profile p = list.remove(a);
                list.add(b, p);
                adapter.notifyItemMoved(a, b);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {}

            @Override
            public void onSelectedChanged(RecyclerView.ViewHolder vh, int state) {
                super.onSelectedChanged(vh, state);
                if (state == ItemTouchHelper.ACTION_STATE_DRAG && vh != null) {
                    vh.itemView.setAlpha(0.75f);
                    vh.itemView.setElevation(12f);
                }
            }

            @Override
            public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                super.clearView(rv, vh);
                vh.itemView.setAlpha(1f);
                vh.itemView.setElevation(0f);
                // 놓는 순간 저장하고 번호를 다시 매긴다.
                config.saveProfiles(list, Math.max(0, list.indexOf(activeRef)));
                rv.post(() -> adapter.notifyDataSetChanged());
            }
        });
        helper.attachToRecyclerView(recycler);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            final TextView text;
            final View handle;

            @SuppressLint("ClickableViewAccessibility")
            VH(View v) {
                super(v);
                text = v.findViewById(R.id.item_text);
                handle = v.findViewById(R.id.item_handle);
                handle.setOnTouchListener((h, e) -> {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) helper.startDrag(this);
                    return false;
                });
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_reorder, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Config.Profile p = list.get(position);
            String mark = p == activeRef ? "  ✓" : "";
            h.text.setText((position + 1) + ".  " + p.label() + mark + "\n      " + p.url());
        }

        @Override
        public int getItemCount() {
            return list.size();
        }
    }
}
